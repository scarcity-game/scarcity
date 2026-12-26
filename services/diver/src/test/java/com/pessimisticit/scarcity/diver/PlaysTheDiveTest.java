package com.pessimisticit.scarcity.diver;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.dockerjava.api.model.ExposedPort;
import com.github.dockerjava.api.model.PortBinding;
import com.github.dockerjava.api.model.Ports;
import com.pessimisticit.scarcity.controller.ServiceProcess;
import com.pessimisticit.scarcity.controller.ServiceToken;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * diver in-process against the real auth, world, subscriptions and microbe (each from its jar, in
 * its own JVM) on one Testcontainers Postgres, world seeded with the dive game, every level of it
 * generated from world's seed (#311). With no area configured and no pause, the diver must find
 * its way round the walls to the stairs down, level after level, down to depth {@link #DEPTH},
 * with no intent of its rejected, and stop there: {@code diver.max-depth} is {@link #DEPTH} (#504).
 */
class PlaysTheDiveTest {

    /** libs/world-seed {@code WorldIds}: the dive game and its depth 0. */
    private static final String DIVE_GAME = "game:00000000-0000-4000-8000-000000000011";
    private static final String DIVE_AREA = "area:00000000-0000-4000-8000-000000000012";
    /** How deep the diver must get: three generated levels walked through (small levels, #395: see WORLD_LEVELS_*). */
    private static final int DEPTH = 3;
    /** The most waits the diver may make on its way down: blocked by a mob now and then, never stuck. */
    private static final int MAX_WAITS = 30;
    /** Small, quick levels (#395, world's {@code world.levels}): about 20 x 15 m, cells of the least side. */
    private static final Map<String, String> SMALL_LEVELS = Map.of(
            "WORLD_LEVELS_MIN_WIDTH", "20", "WORLD_LEVELS_MAX_WIDTH", "21",
            "WORLD_LEVELS_MIN_HEIGHT", "15", "WORLD_LEVELS_MAX_HEIGHT", "16",
            "WORLD_LEVELS_SIDE_MIN", "1.0", "WORLD_LEVELS_SIDE_MAX", "1.1");
    /** world's service principal key at auth (#374). */
    private static final String WORLD_KEY = "world-test-key-0123456789";

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:18.6"));
    private static final List<ServiceProcess> SERVICES = new ArrayList<>();
    private static ServiceProcess auth;
    private static ServiceProcess world;
    private static ServiceProcess subscriptions;

    @BeforeAll
    static void startServices() throws Exception {
        int dbPort = freePort();
        POSTGRES.withCreateContainerCmdModifier(cmd -> cmd.getHostConfig().withPortBindings(
                new PortBinding(Ports.Binding.bindPort(dbPort), new ExposedPort(5432))));
        CompletableFuture<Void> postgres = CompletableFuture.runAsync(POSTGRES::start);
        Map<String, String> db = Map.of(
                "SPRING_DATASOURCE_URL", "jdbc:postgresql://localhost:" + dbPort + "/test",
                "SPRING_DATASOURCE_USERNAME", POSTGRES.getUsername(),
                "SPRING_DATASOURCE_PASSWORD", POSTGRES.getPassword(),
                // The services boot while the container does: their pools wait for it.
                "SPRING_DATASOURCE_HIKARI_INITIALIZATIONFAILTIMEOUT", "60000");
        Path keys = Files.createTempDirectory("service-api-keys");
        Files.writeString(keys.resolve("diver"), Fixtures.KEY + "\n");
        // world's own key (#374): it exchanges it for the token it calls microbe with.
        Files.writeString(keys.resolve("world"), WORLD_KEY + "\n");

        // All four boot at once: each is told the others' addresses, known at launch. microbe and
        // subscriptions fetch auth's keys on the first token they verify, world calls microbe on the
        // first mob's turn (retrying with backoff), subscriptions calls world when a client asks.
        auth = start("auth", db, Map.of("AUTH_SERVICE_KEYS_DIR", keys.toString(),
                "AUTH_PASSWORD_BCRYPT_STRENGTH", "10"));
        String jwks = auth.url + "/api/auth/.well-known/jwks.json";
        // An intelligence service: it needs only auth's keys; world is told its address.
        ServiceProcess microbe = start("microbe", Map.of(), Map.of("AUTH_JWKS_URI", jwks, "MICROBE_SEED", "1"));
        Map<String, String> worldEnv = new HashMap<>(SMALL_LEVELS);
        // microbe plays every mob here, whatever intelligence its species names: none is hostile to the
        // diver, so they only wander.
        for (String principal : List.of("MICROBE", "BRAWLER", "PREDATOR", "GRAZER")) {
            worldEnv.put("WORLD_INTELLIGENCE_SERVICES_" + principal + "_BASEURL", microbe.url);
            worldEnv.put("WORLD_INTELLIGENCE_SERVICES_" + principal + "_RANGE", "8.0");
        }
        worldEnv.putAll(Map.of("AUTH_JWKS_URI", jwks, "WORLD_RANDOM_SEED", "311",
                "AUTH_URL", auth.url, "WORLD_API_KEY", WORLD_KEY));
        world = start("world", db, worldEnv);
        // A failed turn is played again on the next checksum: 1 s here, not 30 s.
        subscriptions = start("subscriptions", db, Map.of("AUTH_JWKS_URI", jwks, "WORLD_URL", world.url,
                "SUBSCRIPTIONS_CHECKSUM_INTERVAL", "1s"));
        postgres.join();
        for (ServiceProcess p : SERVICES) {
            p.awaitReady();
        }
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private static String socket() {
        return subscriptions.url.replace("http:", "ws:") + "/api/subscriptions/ws";
    }

    private static ServiceProcess start(String name, Map<String, String> db, Map<String, String> env)
            throws IOException {
        Map<String, String> all = new HashMap<>(db);
        all.putAll(env);
        ServiceProcess serviceProcess = new ServiceProcess(name, all);
        SERVICES.add(serviceProcess);
        return serviceProcess;
    }

    @AfterAll
    static void stopServices() throws InterruptedException {
        for (ServiceProcess p : SERVICES.reversed()) {
            p.close();
        }
        POSTGRES.stop();
    }

    @Test
    void itFindsTheStairsDownLevelAfterLevel() throws Exception {
        String token = serviceToken(Fixtures.KEY);
        try (ConfigurableApplicationContext diver = new SpringApplicationBuilder(DiverApplication.class).run(
                "--server.port=0",
                "--management.server.port=0",
                "--controller.auth-url=" + auth.url,
                "--controller.world-url=" + world.url,
                "--controller.subscriptions-url=" + socket(),
                "--controller.api-key=" + Fixtures.KEY,
                "--controller.think=0s",
                "--diver.arrival-pause=0s",
                "--diver.max-depth=" + DEPTH,
                "--controller.seed=1")) {
            long deadline = System.nanoTime() + Duration.ofSeconds(150).toNanos();
            Optional<JsonNode> below = Optional.empty();
            while (System.nanoTime() < deadline && below.isEmpty()) {
                Thread.sleep(100);
                below = levelWithTheDiver(token, DEPTH);
            }
            assertThat(below).as("the diver at depth %d after 150 s\n%s\n%s", DEPTH, world.tail(),
                    SERVICES.getLast().tail()).isPresent();

            List<JsonNode> intents = entries(read("/api/world/log?area=" + DIVE_AREA + "&kind=intent", token))
                    .stream().filter(intent -> Fixtures.DIVER.equals(intent.path("resource").asText())).toList();
            List<String> types =
                    intents.stream().map(intent -> intent.path("actionSpec").path("type").asText()).toList();
            assertThat(types).as("steps to the stairs, then down them").last().isEqualTo("traverse");
            // It waits when its way is blocked by something that may move (a mob in a passage, WaitChoice),
            // which depends on where the seeded levels put the mobs, so a wait is allowed; a few, not many.
            List<String> before = types.subList(0, types.size() - 1);
            assertThat(before).as("intents before the last traverse").isNotEmpty()
                    .isSubsetOf("step", "wait").contains("step");
            assertThat(before.stream().filter("wait"::equals).count()).as("waits in %s", types)
                    .isLessThanOrEqualTo(MAX_WAITS);
            MeterRegistry meters = diver.getBean(MeterRegistry.class);
            assertThat(meters.get("diver.intents").tag("outcome", "invalid").counter().count()).isZero();

            // At the last depth the diver rests: told its turn there, it posts nothing, and the level stands
            // still (no one else acts, so no turn follows).
            String last = below.get().path("id").asText();
            Counter resting = meters.get("diver.intents").tag("outcome", "resting").counter();
            long restDeadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
            while (resting.count() == 0 && System.nanoTime() < restDeadline) {
                Thread.sleep(50);
            }
            assertThat(resting.count()).as("turns rested at the last depth").isPositive();
            assertThat(entries(read("/api/world/log?area=" + last + "&kind=intent", token)))
                    .as("intents at the last depth")
                    .noneMatch(intent -> Fixtures.DIVER.equals(intent.path("resource").asText()));
            assertThat(levelWithTheDiver(token, DEPTH + 1)).as("a level below the last").isEmpty();
        }
    }

    /** The area of the dive game at {@code depth} if the diver itself (not its placeholder) is in it. */
    private static Optional<JsonNode> levelWithTheDiver(String token, int depth) throws Exception {
        for (JsonNode area : read("/api/world/resources/" + DIVE_GAME + "/children?type=area", token).path("items")) {
            if (area.path("depth").asInt() != depth) {
                continue;
            }
            if (holdsTheDiver(area.path("id").asText(), token)) {
                return Optional.of(area);
            }
        }
        return Optional.empty();
    }

    private static String serviceToken(String key) throws IOException, InterruptedException {
        HttpResponse<String> response = HTTP.send(HttpRequest.newBuilder(URI.create(auth.url + ServiceToken.PATH))
                .header(ServiceToken.API_KEY_HEADER, key).POST(HttpRequest.BodyPublishers.noBody()).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return JSON.readTree(response.body()).path("token").asText();
    }

    private static List<JsonNode> entries(JsonNode log) {
        List<JsonNode> entries = new ArrayList<>();
        log.path("entries").forEach(entries::add);
        return entries;
    }

    /** Whether the diver is among the area's entities, on any page: a generated level has a wall per cell. */
    private static boolean holdsTheDiver(String areaId, String token) throws Exception {
        for (int page = 0; ; page++) {
            JsonNode entityPage = read("/api/world/resources/" + areaId + "/children?type=entity&page=" + page, token);
            for (JsonNode e : entityPage.path("items")) {
                if (Fixtures.DIVER.equals(e.path("id").asText()) && "diver".equals(e.path("prototype").asText())) {
                    return true;
                }
            }
            if ((long) (page + 1) * entityPage.path("size").asLong() >= entityPage.path("total").asLong()) {
                return false;
            }
        }
    }

    private static JsonNode read(String path, String token) throws IOException, InterruptedException {
        HttpResponse<String> response = HTTP.send(HttpRequest.newBuilder(URI.create(world.url + path))
                .header("Authorization", "Bearer " + token).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as("GET %s: %s", path, response.body()).isEqualTo(200);
        return JSON.readTree(response.body());
    }
}
