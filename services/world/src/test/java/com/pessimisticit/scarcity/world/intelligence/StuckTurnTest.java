package com.pessimisticit.scarcity.world.intelligence;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.pessimisticit.scarcity.world.TestSupport;
import com.pessimisticit.scarcity.world.WorldTest;
import com.pessimisticit.scarcity.world.db.AreaRepository;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.seed.WorldIds;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.data.SpanData;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;

/**
 * A turn whose answer world refuses again and again for one reason (docs/actions.md, "Intelligence services"; #1615).
 * {@code orbital} plays a goblin here and is a stub that answers a step out of reach, or fails, for as many turns as a
 * test says; it has every other creature wait.
 */
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Import(StuckTurnTest.Exporter.class)
class StuckTurnTest extends WorldTest {

    private static final int STUCK_AFTER = 4;
    private static final int FOR_EVER = Integer.MAX_VALUE;
    private static final String GOBLIN = "entity:00000000-0000-4000-8000-0000000000e1";
    private static final Position IN_SIGHT = new Position(3.0, 3.0);
    private static final Position OUT_OF_SIGHT = new Position(500.0, 500.0);
    private static final String STEP = "{\"type\":\"step\",\"params\":{\"to\":{\"x\":900.0,\"y\":900.0}}}";
    private static final Answer REFUSED = new Answer(200, "{\"actionSpec\":" + STEP + "}");
    private static final Answer DOWN = new Answer(503, "{\"error\":\"down\"}");
    private static final Answer WAIT = new Answer(200,
            "{\"actionSpec\":{\"type\":\"wait\",\"params\":{\"duration\":100.0}}}");

    private static final HttpServer STUB;
    /** The entities {@code /turn} was asked about. */
    private static final ConcurrentLinkedQueue<String> ASKED = new ConcurrentLinkedQueue<>();
    /** What the stub answers for {@link #bugged}, and how many more times. */
    private static volatile Answer bad = DOWN;
    private static volatile String bugged = GOBLIN;
    private static final AtomicInteger BAD_LEFT = new AtomicInteger();

    record Answer(int status, String body) {
    }

    static {
        try {
            STUB = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            STUB.createContext("/api/auth/service-token", ex -> reply(ex, new Answer(200,
                    "{\"token\":\"" + TestSupport.serviceToken("world") + "\",\"expiresIn\":900}")));
            STUB.createContext("/turn", StuckTurnTest::turn);
            STUB.setExecutor(Executors.newCachedThreadPool());
            STUB.start();
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Exporter {

        @Bean
        InMemorySpanExporter inMemorySpanExporter() {
            return InMemorySpanExporter.create();
        }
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
        registry.add("world.intelligence.timeout", () -> "1s");
        registry.add("world.intelligence.stuck-after", () -> STUCK_AFTER);
    }

    @Autowired AreaRepository areaRepository;
    @Autowired InMemorySpanExporter spanExporter;
    @Autowired SdkTracerProvider tracerProvider;

    private final ListAppender<ILoggingEvent> logged = new ListAppender<>();
    private double stuckBefore;

    @BeforeEach
    void watch() {
        logged.start();
        dispatcherLog().addAppender(logged);
        spans();
        spanExporter.reset();
        stuckBefore = stuckTurns();
    }

    @AfterEach
    void stopDispatching() throws InterruptedException {
        jdbc.execute("TRUNCATE turn_outbox");
        // A dispatch already in flight finds no row to retry; a service that failed is asked again after its timeout.
        Thread.sleep(1000);
        jdbc.execute("TRUNCATE turn_outbox");
        dispatcherLog().detachAppender(logged);
        ASKED.clear();
    }

    @Test
    void aTurnRefusedAgainAndAgainIsReportedOnceToldToThePlayerAndRetriedUntilItSucceeds() throws Exception {
        answersBadly(GOBLIN, REFUSED, FOR_EVER);
        theHeroWaitsBeside(IN_SIGHT);

        await(() -> asked(GOBLIN) > 3 * STUCK_AFTER);
        assertThat(stuckTurn()).isEqualTo("{\"stuck\":true,\"entity\":\"" + GOBLIN + "\"}");
        assertThat(stuckTurns() - stuckBefore).isEqualTo(1);
        assertReportedOnce();

        BAD_LEFT.set(0);
        await(() -> HERO.equals(area().activeEntity().entity()));
        assertThat(area().time()).isEqualTo(5.0);
        assertThat(stuckTurn()).isEqualTo("{\"stuck\":false}");
    }

    private void assertReportedOnce() {
        List<ILoggingEvent> errors = errors();
        assertThat(errors).hasSize(1);
        Map<String, String> fields = errors.getFirst().getKeyValuePairs().stream()
                .collect(Collectors.toMap(pair -> pair.key, pair -> String.valueOf(pair.value)));
        assertThat(fields).containsEntry("scarcity.area", WorldIds.AREA).containsEntry("scarcity.entity", GOBLIN)
                .containsEntry("scarcity.principal", "orbital").containsEntry("scarcity.action", STEP)
                .containsEntry("scarcity.refusals", String.valueOf(STUCK_AFTER));
        assertThat(fields.get("scarcity.reason")).contains("beyond the entity's reach");

        List<SpanData> failed = spans().stream()
                .filter(span -> span.getName().equals("world.turn.dispatch"))
                .filter(span -> span.getStatus().getStatusCode() == StatusCode.ERROR).toList();
        assertThat(failed).hasSize(1);
        fields.forEach((key, value) -> assertThat(attribute(failed.getFirst(), key)).as(key).isEqualTo(value));
    }

    /** The spans ended so far. */
    private List<SpanData> spans() {
        tracerProvider.forceFlush().join(10, TimeUnit.SECONDS);
        return spanExporter.getFinishedSpanItems();
    }

    private static String attribute(SpanData span, String key) {
        String text = span.getAttributes().get(AttributeKey.stringKey(key));
        return text != null ? text : String.valueOf(span.getAttributes().get(AttributeKey.longKey(key)));
    }

    @Test
    void aCreatureThePlayerCantSeeIsNotNamed() throws Exception {
        answersBadly(GOBLIN, REFUSED, FOR_EVER);
        theHeroWaitsBeside(OUT_OF_SIGHT);

        await(() -> stuckTurns() > stuckBefore);
        assertThat(stuckTurn()).isEqualTo("{\"stuck\":true}");
    }

    @Test
    void anAnswerRefusedAndThenAcceptedIsNotReported() throws Exception {
        // One of them is refused in the hero's advance, the others are the dispatcher's.
        answersBadly(GOBLIN, REFUSED, STUCK_AFTER - 1);
        theHeroWaitsBeside(IN_SIGHT);

        await(() -> HERO.equals(area().activeEntity().entity()));
        assertThat(asked(GOBLIN)).isEqualTo(STUCK_AFTER);
        assertThat(stuckTurns()).isEqualTo(stuckBefore);
        assertThat(errors()).isEmpty();
    }

    @Test
    void aServiceThatIsDownIsNotReportedAsABug() throws Exception {
        answersBadly(GOBLIN, DOWN, FOR_EVER);
        theHeroWaitsBeside(IN_SIGHT);

        await(() -> asked(GOBLIN) > 3 * STUCK_AFTER);
        assertThat(stuckTurn()).isEqualTo("{\"stuck\":false}");
        assertThat(stuckTurns()).isEqualTo(stuckBefore);
        assertThat(errors()).isEmpty();
    }

    @Test
    void aStuckTurnThatHoldsUpNoPlayerIsReportedButNotTold() throws Exception {
        answersBadly(WorldIds.ORBITER, REFUSED, FOR_EVER);
        tx.executeWithoutResult(_ -> areaRepository.offerTurn(WorldIds.AREA, area()));

        await(() -> stuckTurns() > stuckBefore);
        assertThat(stuckTurn()).isEqualTo("{\"stuck\":false}");
    }

    private static void answersBadly(String entity, Answer answer, int times) {
        bugged = entity;
        bad = answer;
        BAD_LEFT.set(times);
    }

    /** The hero waits 5 s; the orbiter and a goblin at {@code position}, both of them orbital's, are up next. */
    private void theHeroWaitsBeside(Position position) throws Exception {
        insertHero();
        tx.executeWithoutResult(_ -> store.create(Prototypes.standard().get("goblin").withPosition(position)
                .withController(entity(WorldIds.ORBITER).controller()).withId(GOBLIN), WorldIds.AREA));
        assertThat(postIntent(waitIntent(HERO, 5.0), TestSupport.userToken(SUB)).statusCode()).isEqualTo(200);
    }

    private String stuckTurn() throws Exception {
        var response = get(port, "/api/world/games/" + WorldIds.GAME + "/stuck-turn", TestSupport.userToken(SUB));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return response.body();
    }

    private static long asked(String entity) {
        return ASKED.stream().filter(entity::equals).count();
    }

    private double stuckTurns() {
        return meters.get("world.turns.stuck").tag("principal", "orbital").counter().count();
    }

    private List<ILoggingEvent> errors() {
        return List.copyOf(logged.list).stream().filter(event -> event.getLevel() == Level.ERROR).toList();
    }

    private static Logger dispatcherLog() {
        return (Logger) LoggerFactory.getLogger(TurnDispatcher.class);
    }

    private static void turn(HttpExchange ex) throws IOException {
        JsonNode asked = JSON.readTree(ex.getRequestBody().readAllBytes());
        String entity = asked.path("entity").asString();
        ASKED.add(entity);
        reply(ex, entity.equals(bugged) && BAD_LEFT.getAndUpdate(left -> Math.max(0, left - 1)) > 0 ? bad : WAIT);
    }

    private static void reply(HttpExchange ex, Answer answer) throws IOException {
        byte[] bytes = answer.body().getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(answer.status(), bytes.length);
        ex.getResponseBody().write(bytes);
        ex.close();
    }

    /** What a test waits for. */
    @FunctionalInterface
    interface Condition {
        boolean holds() throws Exception;
    }

    private static void await(Condition condition) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (!condition.holds()) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("timed out");
            }
            Thread.sleep(20);
        }
    }
}
