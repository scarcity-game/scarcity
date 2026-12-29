package com.pessimisticit.scarcity.world;

import com.pessimisticit.scarcity.resourcemodel.ChangeBatch;
import com.pessimisticit.scarcity.resourcemodel.ChangeSubscriber;
import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.levels.ChosenLevels;
import com.pessimisticit.scarcity.world.levels.LevelLog;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Resource;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.play.Intents;
import com.pessimisticit.scarcity.world.seed.LevelShape;
import com.pessimisticit.scarcity.world.seed.Seeder;
import com.pessimisticit.scarcity.world.seed.WorldIds;
import io.micrometer.core.instrument.MeterRegistry;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
/**
 * The service against a real Postgres and a JWKS endpoint (TestSupport). One
 * Spring context for every subclass; each test starts from a freshly seeded
 * test area. Engine and database rules are the libs' tests; these are the
 * HTTP and wiring layer.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "scarcity.resource-changes.listen=true",
        "management.server.port=0",
        "world.build.sha=abc1234"})
@Import({MiceOnly.class, ChosenLevels.class})
@AutoConfigureMetrics
@AutoConfigureTracing // Boot tests switch metrics export off by default
public abstract class WorldTest {

    protected static final ObjectMapper JSON = new ObjectMapper();
    /** The sub of TestSupport's tokens. */
    protected static final String SUB = "00000000-0000-4000-8000-0000000000aa";
    /** A user-controlled entity some tests insert; the test area has none yet. Before the orbiter by id. */
    protected static final String HERO = "entity:00000000-0000-4000-8000-000000000000";

    /** orbital's service token; the orbiter names orbital as its controller. */
    protected static final String ORBITAL = TestSupport.serviceToken("orbital");
    /** The service token of a principal that controls nothing. */
    protected static final String STRANGER = TestSupport.serviceToken("stranger");

    /** Every batch the service published, in order; cleared before each test. */
    protected static final ConcurrentLinkedQueue<ChangeBatch> BATCHES = new ConcurrentLinkedQueue<>();
    /** The tables a test starts from, as seeded; the rest (the turn outbox, games' activity) tests reset themselves. */
    private static final List<String> SEEDED_TABLES = List.of(
            "resources", "game_totals", "game_events", "mob_memory", "mob_seen_cell", "seen_resource",
            "area_log", "area_log_head");
    /** Where the seeded tables are copied, once per test JVM (one Postgres for every context). */
    private static final String SNAPSHOT_SCHEMA = "seeded_snapshot";
    /** Whether this JVM has seeded and copied the tables yet. */
    private static boolean seeded;
    /** The subscribers already listening: each cached Spring context has its own. */
    private static final Set<ChangeSubscriber> LISTENING = Collections.newSetFromMap(new IdentityHashMap<>());

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", TestSupport.POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", TestSupport.POSTGRES::getUsername);
        registry.add("spring.datasource.password", TestSupport.POSTGRES::getPassword);
        registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri", TestSupport::jwksUri);
    }

    @Autowired protected ResourceStore store;
    @Autowired protected JdbcTemplate jdbc;
    @Autowired protected TransactionTemplate tx;
    @Autowired protected ChosenLevels chosenLevels;
    @Autowired protected LevelLog levelLog;
    @Autowired protected WorldBuildProperties worldBuildProperties;
    @Autowired protected Intents intents;
    @Autowired protected ChangeSubscriber subscriber;
    @Autowired protected MeterRegistry meters;
    @LocalServerPort protected int port;
    @LocalManagementPort protected int mgmtPort;

    protected final HttpClient http;

    protected WorldTest() {
        this.http = HttpClient.newHttpClient();
    }

    @BeforeEach
    void freshTestArea() throws Exception {
        if (LISTENING.add(subscriber)) {
            subscriber.addListener(BATCHES::add);
            // An area's batches come on its own channel (#378); the tests watch the test room's.
            subscriber.listen(WorldIds.AREA).get(10, TimeUnit.SECONDS);
        }
        if (!subscriber.awaitListening(Duration.ofSeconds(10))) {
            throw new IllegalStateException("the subscriber isn't listening");
        }
        if (!seeded) {
            seedAndSnapshot();
            seeded = true;
        }
        tx.executeWithoutResult(_ -> {
            jdbc.execute("TRUNCATE " + String.join(", ", SEEDED_TABLES));
            for (String table : SEEDED_TABLES) {
                jdbc.execute("INSERT INTO " + table + " SELECT * FROM " + SNAPSHOT_SCHEMA + "." + table);
            }
        });
        BATCHES.clear();
    }

    /**
     * Seeds the test and dive games once per test JVM and copies the seeded tables aside: generating
     * and inserting the dive game's depth 0 takes seconds, restoring its rows milliseconds. The tables
     * have no sequences, so the copied rows are the whole seeded state.
     */
    private void seedAndSnapshot() {
        jdbc.execute("TRUNCATE " + String.join(", ", SEEDED_TABLES));
        // A fixed seed, not the service's shared source: the dive game's depth 0 is generated.
        new Seeder(store, tx, new Seeder.Recipe(new SplittableRandom(42), worldBuildProperties.sha(),
                LevelShape.Ranges.FULL, MiceOnly.TABLE), levelLog::start).seed();
        removeTheMice();
        jdbc.execute("DROP SCHEMA IF EXISTS " + SNAPSHOT_SCHEMA + " CASCADE");
        jdbc.execute("CREATE SCHEMA " + SNAPSHOT_SCHEMA);
        for (String table : SEEDED_TABLES) {
            jdbc.execute("CREATE TABLE " + SNAPSHOT_SCHEMA + "." + table + " AS SELECT * FROM " + table);
        }
    }

    /**
     * Takes the test room's three mice (#287) out again, with the queue entries, and puts the area's version back
     * to 3: these tests are about the orbiter alone, and a pending mouse would be up as soon as it acts. The seed
     * itself is tested in libs/world-seed.
     */
    private void removeTheMice() {
        jdbc.update("DELETE FROM resources WHERE id IN (?, ?, ?)",
                WorldIds.MOUSE_1, WorldIds.MOUSE_2, WorldIds.MOUSE_3);
        jdbc.update("UPDATE resources SET version = 3, state = jsonb_set(state, '{pending}', '[]'::jsonb) WHERE id = ?",
                WorldIds.AREA);
    }

    /**
     * Adds {@link #HERO}: idle, can step and wait, controlled by {@link #SUB}. Its id is below the
     * orbiter's, so with both idle from 0 the hero is up and the orbiter pending
     * (docs/actions.md, "Turns").
     */
    protected void insertHero() throws Exception {
        ObjectNode state = (ObjectNode) JSON.readTree("{\"resourceKind\":\"entity\",\"entityKind\":\"player\","
                + "\"prototype\":\"hero\",\"name\":\"hero\","
                + "\"position\":{\"x\":2.0,\"y\":2.0},\"mass\":70000.0,\"speed\":1.0,\"radius\":0.3,"
                + "\"actions\":[\"step\",\"wait\"],"
                + "\"controller\":{\"kind\":\"user\",\"sub\":\"" + SUB + "\"}}");
        Entity hero = WorldJson.MODEL.fromJson(state, Entity.class).withId(HERO);
        tx.executeWithoutResult(transaction -> store.create(hero, WorldIds.AREA));
    }

    /** An arena body for {@link #postGame}: two goblin dens and a wild dog's. */
    protected static final String ARENA = "{\"profile\":\"arena\",\"options\":{\"dens\":["
            + "{\"prototype\":\"goblin\",\"count\":2},{\"prototype\":\"wild-dog\",\"count\":1}]}}";

    protected HttpResponse<String> postGame(String body, String token) throws Exception {
        HttpRequest.Builder requestBuilder = HttpRequest
                .newBuilder(URI.create("http://127.0.0.1:" + port + "/api/world/games"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (token != null) {
            requestBuilder.header("Authorization", "Bearer " + token);
        }
        return http.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofString());
    }

    protected HttpResponse<String> get(int serverPort, String path, String token, String... headers) throws Exception {
        HttpRequest.Builder requestBuilder =
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + serverPort + path));
        if (token != null) {
            requestBuilder.header("Authorization", "Bearer " + token);
        }
        for (int i = 0; i < headers.length; i += 2) {
            requestBuilder.header(headers[i], headers[i + 1]);
        }
        return http.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofString());
    }

    /** {@code POST /api/world/intents} with the given headers (name, value, ...) and no token. */
    protected HttpResponse<String> postIntentWith(String body, String... headers) throws Exception {
        HttpRequest.Builder requestBuilder = HttpRequest
                .newBuilder(URI.create("http://127.0.0.1:" + port + "/api/world/intents"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        for (int i = 0; i < headers.length; i += 2) {
            requestBuilder.header(headers[i], headers[i + 1]);
        }
        return http.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofString());
    }

    protected HttpResponse<String> postIntent(String body, String token) throws Exception {
        HttpRequest.Builder requestBuilder = HttpRequest
                .newBuilder(URI.create("http://127.0.0.1:" + port + "/api/world/intents"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (token != null) {
            requestBuilder.header("Authorization", "Bearer " + token);
        }
        return http.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofString());
    }

    protected static String waitIntent(String entity, double duration) {
        return "{\"entity\":\"" + entity + "\",\"actionSpec\":{\"type\":\"wait\",\"params\":{\"duration\":" + duration
                + "}}}";
    }

    protected static JsonNode json(HttpResponse<String> response) throws Exception {
        return JSON.readTree(response.body());
    }

    protected Resource resource(String id) {
        return store.get(id).orElseThrow();
    }

    protected Area area() {
        return (Area) resource(WorldIds.AREA);
    }

    protected Entity entity(String id) {
        return (Entity) resource(id);
    }

    /** The entities in an area, as stored. */
    protected List<Entity> children(String areaId) {
        return resource(areaId).children().stream().filter(id -> id.startsWith("entity:")).map(this::entity).toList();
    }
}
