package com.pessimisticit.scarcity.world.intelligence;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.TestSupport;
import com.pessimisticit.scarcity.world.WorldTest;
import com.pessimisticit.scarcity.world.db.AreaRepository;
import com.pessimisticit.scarcity.world.model.Compass;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Heard;
import com.pessimisticit.scarcity.world.model.LastSeen;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.Noise;
import com.pessimisticit.scarcity.world.play.AreaAdvance;
import com.pessimisticit.scarcity.world.seed.WorldIds;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;


/**
 * world dispatching turns to an intelligence service (docs/actions.md, "Intelligence services";
 * #373). The orbiter's controller, {@code orbital}, is registered here as an intelligence service
 * whose {@code /turn} is a stub, as is auth's token exchange. The outbox's own rules (claiming,
 * two dispatchers, leases) are libs/world-db's TurnOutboxTest.
 */
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class TurnDispatchTest extends WorldTest {

    private static final HttpServer STUB;
    /** What the stub's {@code /turn} does next; the default answers 503. */
    private static final AtomicReference<Turns> TURNS = new AtomicReference<>();
    /** The bodies {@code /turn} was posted, and their Authorization headers. */
    private static final ConcurrentLinkedQueue<JsonNode> ASKED = new ConcurrentLinkedQueue<>();
    private static final ConcurrentLinkedQueue<String> AUTHORIZATIONS = new ConcurrentLinkedQueue<>();
    private static final String WAIT = "{\"actionSpec\":{\"type\":\"wait\",\"params\":{\"duration\":1.0}},"
            + "\"reported\":{\"choices\":[\"wait\"]}}";

    private static final Duration TIMEOUT = Duration.ofSeconds(2);

    /** The stub's answer to one turn: a status and a body. */
    @FunctionalInterface
    interface Turns {
        Answer next(JsonNode asked) throws Exception;
    }

    record Answer(int status, String body) {
    }

    static {
        try {
            STUB = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            STUB.createContext("/api/auth/service-token", ex -> reply(ex, 200,
                    "{\"token\":\"" + TestSupport.serviceToken("world") + "\",\"expiresIn\":900}"));
            STUB.createContext("/turn", TurnDispatchTest::turn);
            // Several at once: an intent the stub posts to world runs an advance that asks it again.
            STUB.setExecutor(Executors.newCachedThreadPool());
            STUB.start();
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
        down();
    }

    @DynamicPropertySource
    static void intelligence(DynamicPropertyRegistry registry) {
        String base = "http://127.0.0.1:" + STUB.getAddress().getPort();
        registry.add("world.intelligence.services.orbital.base-url", () -> base);
        registry.add("world.intelligence.services.orbital.range", () -> "8.0");
        registry.add("world.intelligence.auth-url", () -> base);
        registry.add("world.intelligence.api-key", () -> "test-key");
        registry.add("world.intelligence.backoff", () -> "10ms");
        registry.add("world.intelligence.backoff-max", () -> "40ms");
        registry.add("world.intelligence.poll", () -> "50ms");
        registry.add("world.intelligence.timeout", () -> TIMEOUT.toMillis() + "ms");
        registry.add("world.intelligence.lease", () -> "5s");
    }

    @Autowired AreaRepository areaRepository;
    @Autowired AreaAdvance areaAdvance;

    @AfterEach
    void stopDispatching() throws InterruptedException {
        down();
        jdbc.execute("TRUNCATE turn_outbox");
        // A dispatch already in flight gets its 503 and finds no row to retry.
        Thread.sleep(300);
        jdbc.execute("TRUNCATE turn_outbox");
        ASKED.clear();
        AUTHORIZATIONS.clear();
    }

    @Test
    void theOrbitersTurnIsAskedOfItsServiceAndTheAnswerApplied() throws Exception {
        answers(List.of(new Answer(200, WAIT)));
        offerTheOrbitersTurn();

        await(() -> intents() == 1);
        assertThat(area().time()).isEqualTo(1.0);
        JsonNode asked = ASKED.peek();
        assertThat(asked.path("entity").asText()).isEqualTo(WorldIds.ORBITER);
        assertThat(asked.path("self").path("id").asText()).isEqualTo(WorldIds.ORBITER);
        assertThat(asked.path("area").asText()).isEqualTo(WorldIds.AREA);
        assertThat(asked.path("range").asDouble()).isEqualTo(8.0);
        assertThat(asked.path("version").asLong()).isPositive();
        assertThat(asked.path("cells").isArray()).isTrue();
        // world's own service token, a JWT from the exchange.
        assertThat(AUTHORIZATIONS.peek()).startsWith("Bearer ey");
        // Logged as the orbital's intent, with what it reported.
        JsonNode entry = JSON.readTree(jdbc.queryForObject(
                "SELECT body::text FROM area_log WHERE area_id = ? AND kind = 'intent'", String.class, WorldIds.AREA));
        assertThat(entry.path("controller").path("principal").asText()).isEqualTo("orbital");
        assertThat(entry.path("reported").path("choices").path(0).asText()).isEqualTo("wait");
        // An intelligence service plays creatures, not characters: nobody acted in the game (#503).
        assertThat(jdbc.queryForList("SELECT last_intent_at FROM area_log_head WHERE area_id = ?", Object.class,
                WorldIds.AREA)).containsOnlyNulls();
    }

    @Test
    void whatTheMobRemembersIsSentAndSavedWithTheAdvance() throws Exception {
        // One foe last seen where the orbiter is, so it sees that place is empty; another far out of sight.
        Position here = ((Entity) resource(WorldIds.ORBITER)).position();
        LastSeen gone = new LastSeen("entity:00000000-0000-4000-8000-0000000000f1", here, 0.0);
        LastSeen far = new LastSeen("entity:00000000-0000-4000-8000-0000000000f2", new Position(500.0, 500.0), 0.0);
        jdbc.update("INSERT INTO mob_memory (entity, memory) VALUES (?, ?::jsonb)", WorldIds.ORBITER,
                WorldJson.MODEL.toJson(new Memory(List.of(gone, far), null)));
        answers(List.of(new Answer(200, WAIT)));
        offerTheOrbitersTurn();

        await(() -> intents() == 1);
        Memory sent = WorldJson.MODEL.fromJson(ASKED.peek().path("memory").toString(), Memory.class);
        assertThat(sent.lastSeen()).containsExactly(far);
        String saved = jdbc.queryForObject("SELECT memory::text FROM mob_memory WHERE entity = ?", String.class,
                WorldIds.ORBITER);
        assertThat(WorldJson.MODEL.fromJson(saved, Memory.class).lastSeen()).containsExactly(far);
    }

    @Test
    void whatAMobHeardIsInItsNextTurnOfTheAdvanceAndSavedAndNotShown() throws Exception {
        String south = goblin("entity:00000000-0000-4000-8000-0000000000e1", new Position(8.0, 2.0));
        String west = goblin("entity:00000000-0000-4000-8000-0000000000e2", new Position(6.0, 4.0));
        // The test before may have left the service failing; no advance asks it again until the timeout is over.
        Thread.sleep(TIMEOUT.toMillis());
        // The dispatched turn is the orbiter's, an npc's: it steps away, heard by both. The advance asks for one, not
        // the other.
        String step = "{\"actionSpec\":{\"type\":\"step\",\"params\":{\"to\":{\"x\":8.0,\"y\":6.0}}}}";
        answers(List.of(new Answer(200, step), new Answer(200, WAIT)));
        offerTheOrbitersTurn();

        await(() -> intents() == 2);
        Heard toTheNorth = new Heard(Noise.Kind.STEP, 2.5, Compass.NORTH, 0.0);
        JsonNode asked = ASKED.stream().filter(request -> request.path("entity").asText().equals(south)).findFirst()
                .orElseThrow();
        assertThat(WorldJson.MODEL.fromJson(asked.path("memory").toString(), Memory.class).heard())
                .containsExactly(toTheNorth);
        assertThat(saved(south).heard()).containsExactly(toTheNorth);
        assertThat(saved(west).heard()).as("though its turn was never answered")
                .containsExactly(new Heard(Noise.Kind.STEP, 2.5, Compass.EAST, 0.0));
        assertThat(WorldJson.MODEL.toJson(resource(south))).as("a client can't read it").doesNotContain("heard");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM area_log WHERE body::text LIKE '%\"heard\"%' "
                + "OR body::text LIKE '%\"hear\"%'", Integer.class)).as("nor in the log").isZero();
    }

    @Test
    void aSleepingMobIsNotAskedUntilANoiseWakesItAndThenKnowsWhatWokeIt() throws Exception {
        String mob = goblin("entity:00000000-0000-4000-8000-0000000000e1", new Position(8.0, 2.0));
        // The test before may have left the service failing; no advance asks it again until the timeout is over.
        Thread.sleep(TIMEOUT.toMillis());
        String sleep = "{\"actionSpec\":{\"type\":\"sleep\",\"params\":{}}}";
        String step = "{\"actionSpec\":{\"type\":\"step\",\"params\":{\"to\":{\"x\":8.0,\"y\":6.0}}}}";
        // The orbiter waits, the goblin sleeps, the orbiter waits twice more, then steps away; the goblin is asked
        // again.
        answers(List.of(new Answer(200, WAIT), new Answer(200, sleep), new Answer(200, WAIT), new Answer(200, WAIT),
                new Answer(200, step), new Answer(200, WAIT)));
        offerTheOrbitersTurn();

        await(() -> intents() == 6);
        List<JsonNode> asked = ASKED.stream().filter(request -> request.path("entity").asText().equals(mob)).toList();
        assertThat(asked).extracting(request -> request.path("since").asDouble()).startsWith(0.0, 3.0);
        assertThat(WorldJson.MODEL.fromJson(asked.get(1).path("memory").toString(), Memory.class).heard())
                .containsExactly(new Heard(Noise.Kind.STEP, 2.5, Compass.NORTH, 3.0));
    }

    /** Adds a goblin that {@code orbital} plays, idle; returns its id. */
    private String goblin(String id, Position at) {
        Entity goblin = Prototypes.standard().get("goblin").withPosition(at)
                .withController(entity(WorldIds.ORBITER).controller())
                .withId(id);
        tx.executeWithoutResult(_ -> store.create(goblin, WorldIds.AREA));
        return id;
    }

    private Memory saved(String mob) {
        return WorldJson.MODEL.fromJson(jdbc.queryForObject("SELECT memory::text FROM mob_memory WHERE entity = ?",
                String.class,
                mob), Memory.class);
    }

    @Test
    void whatAServiceKeepsInMindComesBackWithTheMobsNextTurn() throws Exception {
        String thinking = WAIT.substring(0, WAIT.lastIndexOf('}')) + ",\"mind\":{\"mode\":\"hunt\",\"since\":0.0}}";
        // The first is the dispatched turn's; the advance asks the second and the third itself.
        answers(List.of(
                new Answer(200, thinking), new Answer(200, WAIT), new Answer(200, thinking.replace("hunt", "flee"))));
        offerTheOrbitersTurn();

        await(() -> intents() == 3);
        assertThat(ASKED).extracting(request -> request.path("memory").path("mind").path("mode").asText(""))
                .startsWith("", "hunt", "hunt", "flee");
        assertThat(jdbc.queryForObject("SELECT memory->'mind'->>'mode' FROM mob_memory WHERE entity = ?", String.class,
                WorldIds.ORBITER)).isEqualTo("flee");
        assertThat(WorldJson.MODEL.toJson(resource(WorldIds.ORBITER))).as("a client can't read it")
                .doesNotContain("mind");
    }

    @Test
    void theAdvanceGoesOnThroughEveryTurnTheServiceDecides() throws Exception {
        // The first answer is the dispatched turn's; the advance it starts asks for the orbiter's next
        // turns itself, in memory, until the service fails (503): one advance, so one area version.
        // The test before may have left the service failing; no advance asks it again until the timeout is over.
        Thread.sleep(TIMEOUT.toMillis());
        long version = area().version();
        answers(List.of(new Answer(200, WAIT), new Answer(200, WAIT), new Answer(200, WAIT)));
        offerTheOrbitersTurn();

        await(() -> intents() == 3);
        assertThat(area().time()).isEqualTo(3.0);
        assertThat(area().version()).isEqualTo(version + 1);
        // The in-advance turns saw the orbiter as the advance had it: idle, at its own version.
        assertThat(ASKED).extracting(request -> request.path("since").asDouble()).startsWith(0.0, 1.0, 2.0);
    }

    @Test
    void aServiceDownForAWhileGivesExactlyOneIntentOnceItIsUp() throws Exception {
        double failed = dispatched("failed");
        answers(List.of(new Answer(503, "down"), new Answer(500, "boom"), new Answer(200, "not json"),
                new Answer(200, WAIT)));
        offerTheOrbitersTurn();

        await(() -> intents() == 1);
        assertThat(ASKED).hasSizeGreaterThanOrEqualTo(4);
        assertThat(area().time()).isEqualTo(1.0);
        assertThat(dispatched("failed") - failed).isGreaterThanOrEqualTo(3);
    }

    @Test
    void anAnswerToATurnThatIsNoLongerUpIsDropped() throws Exception {
        double stale = dispatched("stale");
        // While the service thinks, the orbiter's turn is taken by an intent posted directly.
        TURNS.set(asked -> {
            TURNS.set(TurnDispatchTest::unavailable);
            assertThat(postIntent(waitIntent(WorldIds.ORBITER, 2.0), ORBITAL).statusCode()).isEqualTo(200);
            return new Answer(200, WAIT);
        });
        offerTheOrbitersTurn();

        await(() -> dispatched("stale") > stale);
        assertThat(intents()).isEqualTo(1);
        assertThat(area().time()).isEqualTo(2.0);
    }

    @Test
    void aTurnClaimedByADispatcherThatDiedIsDispatchedOnceItsLeaseEnds() throws Exception {
        answers(List.of(new Answer(200, WAIT)));
        // Another pod claimed the orbiter's turn and died: its lease runs for an hour.
        jdbc.update("INSERT INTO turn_outbox (area_id, entity, since, principal, attempts, next_at) "
                + "VALUES (?, ?, 0.0, 'orbital', 1, now() + interval '1 hour')", WorldIds.AREA, WorldIds.ORBITER);
        Thread.sleep(200);
        assertThat(ASKED).isEmpty();

        jdbc.update("UPDATE turn_outbox SET next_at = now() WHERE area_id = ?", WorldIds.AREA);
        await(() -> intents() == 1);
        assertThat(area().time()).isEqualTo(1.0);
    }

    @Test
    void anAreaWhoseTurnIsNotAnIntelligencesHasNoRow() throws Exception {
        offerTheOrbitersTurn();
        insertHero();
        // Refreshing the queue writes it: the hero is up (its id is below the orbiter's), a user's
        // turn, so the commit clears the orbiter's row.
        tx.executeWithoutResult(status -> areaAdvance.refreshQueue(WorldIds.AREA));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM turn_outbox", Integer.class)).isZero();
    }

    @Test
    void refreshingTheQueueOfAFreshlySeededAreaOffersItsTurnAndWritesNothing() {
        down();
        jdbc.execute("TRUNCATE turn_outbox");
        long version = area().version();

        // What the startup runner does for each area the seed created.
        Boolean wrote = tx.execute(status -> areaAdvance.refreshQueue(WorldIds.AREA));
        assertThat(wrote).isFalse();

        assertThat(area().version()).as("the seeded queue is right, so nothing is written").isEqualTo(version);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM turn_outbox WHERE entity = ?", Integer.class,
                WorldIds.ORBITER)).isEqualTo(1);
    }

    private void offerTheOrbitersTurn() {
        tx.executeWithoutResult(status -> areaRepository.offerTurn(WorldIds.AREA, area()));
    }

    private int intents() {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM area_log WHERE area_id = ? AND kind = 'intent'",
                Integer.class, WorldIds.AREA);
        return count == null ? 0 : count;
    }

    private double dispatched(String outcome) {
        var counter = meters.find("world.turns.dispatched").tag("principal", "orbital").tag("outcome", outcome)
                .counter();
        return counter == null ? 0 : counter.count();
    }

    /** The stub answers these in turn, then 503 to everything. */
    private static void answers(List<Answer> answers) {
        ConcurrentLinkedQueue<Answer> queue = new ConcurrentLinkedQueue<>(answers);
        TURNS.set(asked -> {
            Answer answer = queue.poll();
            return answer == null ? unavailable(asked) : answer;
        });
    }

    private static void down() {
        TURNS.set(TurnDispatchTest::unavailable);
    }

    private static Answer unavailable(JsonNode unused) {
        return new Answer(503, "{\"error\":\"down\"}");
    }
    private static void turn(HttpExchange ex) throws IOException {
        try {
            JsonNode asked = JSON.readTree(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            ASKED.add(asked);
            AUTHORIZATIONS.add(String.valueOf(ex.getRequestHeaders().getFirst("Authorization")));
            Answer answer = TURNS.get().next(asked);
            reply(ex, answer.status(), answer.body());
        } catch (Exception e) {
            reply(ex, 500, String.valueOf(e));
        }
    }

    private static void reply(HttpExchange ex, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(status, bytes.length);
        ex.getResponseBody().write(bytes);
        ex.close();
    }

    private static void await(BooleanSupplier done) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (!done.getAsBoolean()) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("timed out");
            }
            Thread.sleep(20);
        }
    }
}
