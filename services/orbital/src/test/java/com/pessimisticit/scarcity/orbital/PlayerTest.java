package com.pessimisticit.scarcity.orbital;


import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import ch.qos.logback.classic.Level;
import com.pessimisticit.scarcity.controller.CapturedLogs;
import com.pessimisticit.scarcity.controller.Outcome;
import com.pessimisticit.scarcity.controller.OutcomeCounters;
import com.pessimisticit.scarcity.controller.Player;
import com.pessimisticit.scarcity.controller.StubWorld;
import com.pessimisticit.scarcity.controller.StubWorld.Answer;
import com.pessimisticit.scarcity.controller.TestClock;
import com.pessimisticit.scarcity.controller.TurnFrame;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class PlayerTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String WAIT = "\"type\":\"wait\"";
    private static final String BUSY_ORBITER = StubWorld.IDLE_ORBITER.replace("\"controller\"",
            "\"actionInProgress\":{\"type\":\"wait\",\"params\":{\"duration\":1.0},\"start\":0.0,\"end\":1.0,"
                    + "\"timing\":\"none\"},"
                    + "\"controller\"");

    private final StubWorld stubWorld;
    private final TestClock testClock;
    private final SimpleMeterRegistry meters;

    PlayerTest() throws IOException {
        this.stubWorld = new StubWorld();
        this.testClock = new TestClock();
        this.meters = new SimpleMeterRegistry();
    }

    @AfterEach
    void stop() {
        stubWorld.close();
    }

    @BeforeEach
    void inTheArea() {
        // The test area as orbital sees it each turn: the orbiter and its target.
        stubWorld.entity(StubWorld.ORBITER, 1, armed(StubWorld.IDLE_ORBITER));
        stubWorld.children(StubWorld.AREA, List.of(StubWorld.ORBITER, StubWorld.PILLAR));
    }

    private static final String PEBBLES = "item:00000000-0000-4000-8000-000000000008";

    /** {@code orbiter}'s state, carrying its pebbles. */
    private static String armed(String orbiter) {
        return "{\"children\":[\"" + PEBBLES + "\"]," + orbiter.substring(1);
    }

    private Player player(Map<String, Double> weights) {
        return Fixtures.player(stubWorld.url(), weights, testClock, meters);
    }

    private Outcome turn(Player player) {
        return player.turn(stubWorld.turn(StubWorld.ORBITER));
    }

    private JsonNode lastIntent() throws IOException {
        return JSON.readTree(stubWorld.posts().getLast().body());
    }

    private double count(Outcome outcome) {
        return meters.get("orbital.intents").tag("outcome", outcome.tag()).counter().count();
    }

    @Test
    void anIdleEntityGetsAStepOnTheOrbitWithIfVersionAndTheDraw() throws IOException {
        stubWorld.entity(StubWorld.ORBITER, 812, armed(StubWorld.IDLE_ORBITER));
        Player player = player(Map.of("step", 2.0, "wait", 1.0, "throw", 1.0));
        Outcome outcome;
        int turns = 0;
        do {
            outcome = turn(player);
        } while (++turns < 200 && !lastIntent().path("actionSpec").path("type").asText().equals("step"));
        assertThat(lastIntent().path("actionSpec").path("type").asText()).as("a step within 200 turns")
                .isEqualTo("step");
        assertThat(outcome).isEqualTo(Outcome.OK);

        JsonNode intent = lastIntent();
        assertThat(intent.path("entity").asText()).isEqualTo(StubWorld.ORBITER);
        assertThat(intent.path("ifVersion").asLong()).isEqualTo(812);
        JsonNode to = intent.path("actionSpec").path("params").path("to");
        assertThat(Math.hypot(to.path("x").asDouble() - 5.0, to.path("y").asDouble() - 4.0)).isCloseTo(3.0,
                within(1e-9));
        assertThat(intent.path("actionSpec").path("params").size()).isEqualTo(1);

        assertThat(intent.path("reported").has("draw")).as("the pick's draw is not reported").isFalse();
        assertThat(JSON.convertValue(intent.path("reported").path("choices"), String[].class))
                .containsExactly("step", "wait", "throw");
        assertThat(player.lastAccepted()).contains(testClock.instant());
        assertThat(count(Outcome.OK)).isPositive();
    }

    @Test
    void everyWorldRequestCarriesTheServiceTokenAndNotTheKey() {
        Player player = player(Map.of("throw", 1.0));
        turn(player);
        turn(player);
        assertThat(stubWorld.tokensIssued()).isEqualTo(1);
        assertThat(stubWorld.worldRequests()).hasSize(8); // orbiter, the area's entities and cells, intent; twice
        assertThat(stubWorld.worldRequests()).allSatisfy(request -> {
            assertThat(request.header("Authorization")).isEqualTo("Bearer token-1");
            assertThat(request.header("X-Api-Key")).isNull();
        });
    }

    @Test
    void restCallsSwitchToANewTokenTenMinutesIntoAFifteenMinuteOne() {
        // a turn: GET the entity, the area's entities and cells, POST the intent
        Player player = player(Map.of("wait", 1.0));
        turn(player);
        testClock.advance(Duration.ofMinutes(10).minusSeconds(1));
        turn(player);
        testClock.advance(Duration.ofSeconds(1));
        turn(player);
        testClock.advance(Duration.ofMinutes(9));
        turn(player);
        assertThat(stubWorld.tokensIssued()).isEqualTo(2);
        assertThat(stubWorld.worldRequests()).extracting(request -> request.header("Authorization")).containsExactly(
                "Bearer token-1", "Bearer token-1", "Bearer token-1", "Bearer token-1",
                "Bearer token-1", "Bearer token-1", "Bearer token-1", "Bearer token-1",
                "Bearer token-2", "Bearer token-2", "Bearer token-2", "Bearer token-2",
                "Bearer token-2", "Bearer token-2", "Bearer token-2", "Bearer token-2");
    }

    @Test
    void onlyTheEntitysActionsAreChosen() throws IOException {
        stubWorld.entity(StubWorld.ORBITER, 1,
                StubWorld.IDLE_ORBITER.replace("[\"step\",\"wait\",\"throw\"]", "[\"wait\"]"));
        Player player = player(Fixtures.WEIGHTS);
        for (int i = 0; i < 20; i++) {
            assertThat(turn(player)).isEqualTo(Outcome.OK);
            assertThat(lastIntent().path("actionSpec").path("type").asText()).isEqualTo("wait");
            assertThat(JSON.convertValue(lastIntent().path("reported").path("choices"), String[].class))
                    .containsExactly("wait");
        }
    }

    @Test
    void anEntityWithNoneOfOrbitalsChoicesAmongItsActionsIsUnavailable() {
        stubWorld.entity(StubWorld.ORBITER, 1,
                StubWorld.IDLE_ORBITER.replace("[\"step\",\"wait\",\"throw\"]", "[\"fly\"]"));
        assertThat(turn(player(Fixtures.WEIGHTS))).isEqualTo(Outcome.UNAVAILABLE);
        assertThat(stubWorld.posts()).isEmpty();
    }

    @Test
    void waitSendsItsDuration() throws IOException {
        assertThat(turn(player(Map.of("wait", 1.0)))).isEqualTo(Outcome.OK);
        assertThat(lastIntent().path("actionSpec").toString())
                .isEqualTo("{\"type\":\"wait\",\"params\":{\"duration\":1.0}}");
    }

    @Test
    void itThrowsWhatItCarriesAtThePillar() throws IOException {
        assertThat(turn(player(Map.of("throw", 1.0)))).isEqualTo(Outcome.OK);
        assertThat(lastIntent().path("actionSpec")).isEqualTo(JSON.readTree("""
                {"type":"throw","params":{"item":"%s","target":"%s"}}""".formatted(PEBBLES, StubWorld.PILLAR)));
    }

    @Test
    void itThrowsAtTheNearestPillar() throws IOException {
        String near = "entity:00000000-0000-4000-8000-000000000099";
        stubWorld.entity(near, 1, StubWorld.PILLAR_STATE.replace("\"x\":5.0,\"y\":4.0", "\"x\":7.0,\"y\":4.5"));
        stubWorld.children(StubWorld.AREA, List.of(StubWorld.ORBITER, StubWorld.PILLAR, near));
        assertThat(turn(player(Map.of("throw", 1.0)))).isEqualTo(Outcome.OK);
        assertThat(lastIntent().path("actionSpec").path("params").path("target").asText()).isEqualTo(near);
    }

    @Test
    void withItsLastPebbleThrownItWaits() throws IOException {
        stubWorld.entity(StubWorld.ORBITER, 1, StubWorld.IDLE_ORBITER);
        assertThat(turn(player(Map.of("throw", 1.0)))).isEqualTo(Outcome.FALLBACK);
        assertThat(lastIntent().path("reported").path("considered").path("throw").path("infeasible").asText())
                .isEqualTo("nothing left to throw");
    }

    @Test
    void aBusyEntityIsLeftAlone() {
        stubWorld.entity(StubWorld.ORBITER, 3, BUSY_ORBITER);
        assertThat(turn(player(Fixtures.WEIGHTS))).isEqualTo(Outcome.STALE);
        assertThat(stubWorld.posts()).isEmpty();
    }

    @Test
    void aTurnForAnOlderVersionIsLeftForTheNextTurn() {
        stubWorld.entity(StubWorld.ORBITER, 5, StubWorld.IDLE_ORBITER);
        // Someone else is up, so the orbiter is ahead of the turn but not the active entity.
        stubWorld.entityAnswer(StubWorld.AREA, StubWorld.Answer.ok("{\"resourceKind\":\"area\",\"id\":\""
                + StubWorld.AREA + "\",\"version\":9,\"children\":[],\"name\":\"room\",\"time\":0.0,\"depth\":0,"
                + "\"activeEntity\":{\"entity\":\"" + StubWorld.PILLAR
                + "\",\"controller\":{\"kind\":\"service\",\"principal\":\"orbital\"},\"since\":0.0}}"));
        Player player = player(Fixtures.WEIGHTS);
        assertThat(player.turn(new TurnFrame(StubWorld.AREA, StubWorld.ORBITER, 4, 0.0))).isEqualTo(Outcome.STALE);
        assertThat(stubWorld.posts()).isEmpty();
        assertThat(count(Outcome.STALE)).isEqualTo(1.0);
    }

    @Test
    void a409IsAConflictAndTheNextTurnPostsOnItsVersion() {
        stubWorld.intents(body -> Answer.error(409, "not up"));
        Player player = player(Fixtures.WEIGHTS);
        assertThat(turn(player)).isEqualTo(Outcome.CONFLICT);
        stubWorld.intents(body -> Answer.ok(StubWorld.ACCEPTED));
        stubWorld.entity(StubWorld.ORBITER, 2, StubWorld.IDLE_ORBITER);
        assertThat(turn(player)).isEqualTo(Outcome.OK);
        assertThat(stubWorld.posts().getLast().body()).contains("\"ifVersion\":2");
        assertThat(count(Outcome.CONFLICT)).isEqualTo(1.0);
    }

    @Test
    void anInvalidWaitIsWarnedOnceAndNothingIsBenched() {
        stubWorld.intents(body -> body.contains(WAIT) ? Answer.error(422, "wait: not in the entity's actions")
                : Answer.ok(StubWorld.ACCEPTED));
        Player player = player(Map.of("wait", 1.0, "step", 1.0));
        try (CapturedLogs logs = new CapturedLogs()) {
            int invalid = 0;
            for (int i = 0; i < 100; i++) {
                Outcome outcome = turn(player);
                assertThat(outcome).isIn(Outcome.OK, Outcome.INVALID);
                invalid += outcome == Outcome.INVALID ? 1 : 0;
                // wait stays among the choices drawn from: a refusal benches nothing.
                assertThat(stubWorld.posts().getLast().body()).contains("\"choices\":[\"step\",\"wait\"]");
            }
            assertThat(invalid).as("wait drawn and refused again and again, about half the time").isBetween(30, 70);
            assertThat(logs.at(Level.WARN)).containsExactly(
                    "wait rejected, waiting instead: wait: not in the entity's actions");
        }
    }

    @Test
    void aTargetNotInTheAreaMakesThrowInfeasibleSoTheOrbiterWaits() throws IOException {
        stubWorld.children(StubWorld.AREA, List.of(StubWorld.ORBITER));
        Player player = player(Map.of("throw", 1.0));
        try (CapturedLogs logs = new CapturedLogs()) {
            assertThat(turn(player)).isEqualTo(Outcome.FALLBACK);
            assertThat(turn(player)).isEqualTo(Outcome.FALLBACK);
            assertThat(stubWorld.posts()).hasSize(2).allSatisfy(request -> assertThat(request.body()).contains(WAIT));
            assertThat(logs.at(Level.WARN)).isEmpty();
        }
        JsonNode reported = lastIntent().path("reported");
        assertThat(reported.path("fallback").path("reason").asText()).isEqualTo("no feasible choice");
        assertThat(reported.path("considered").path("throw").path("infeasible").asText())
                .isEqualTo("no pillar in " + StubWorld.AREA);
        assertThat(count(Outcome.FALLBACK)).isEqualTo(2.0);
        assertThat(count(Outcome.UNAVAILABLE)).isZero();
        assertThat(player.lastAccepted()).isPresent();

        // Back in the area: throw is feasible again on the next turn.
        stubWorld.children(StubWorld.AREA, List.of(StubWorld.ORBITER, StubWorld.PILLAR));
        assertThat(turn(player)).isEqualTo(Outcome.OK);
        assertThat(lastIntent().path("actionSpec").path("type").asText()).isEqualTo("throw");
    }

    @Test
    void aRejectedChoiceFallsBackToAWaitInTheSameTurnWithNoDraw() throws IOException {
        stubWorld.intents(body -> body.contains("\"type\":\"throw\"")
                ? Answer.error(422, "throw: starts touching") : Answer.ok(StubWorld.ACCEPTED));
        assertThat(turn(player(Map.of("throw", 1.0)))).isEqualTo(Outcome.FALLBACK);
        assertThat(stubWorld.posts()).hasSize(2);
        JsonNode intent = lastIntent();
        assertThat(intent.path("actionSpec").path("type").asText()).isEqualTo("wait");
        assertThat(intent.path("actionSpec").path("params").path("duration").asDouble()).isEqualTo(1.0);
        assertThat(intent.path("ifVersion").asLong()).isEqualTo(1);
        assertThat(intent.path("reported").has("draw")).isFalse();
        assertThat(intent.path("reported").path("fallback").path("reason").asText())
                .isEqualTo("rejected: throw: starts touching");
        assertThat(count(Outcome.INVALID)).isZero();
    }

    @Test
    void aRejectedFallbackIsInvalidAndNotRetried() {
        stubWorld.intents(body -> Answer.error(422, "no"));
        assertThat(turn(player(Map.of("throw", 1.0)))).isEqualTo(Outcome.INVALID);
        assertThat(stubWorld.posts()).hasSize(2);
    }

    @Test
    void withoutWaitAmongItsActionsThereIsNoFallback() {
        stubWorld.entity(StubWorld.ORBITER, 1,
                StubWorld.IDLE_ORBITER.replace("[\"step\",\"wait\",\"throw\"]", "[\"throw\"]"));
        stubWorld.children(StubWorld.AREA, List.of(StubWorld.ORBITER));
        assertThat(turn(player(Map.of("throw", 1.0)))).isEqualTo(Outcome.UNAVAILABLE);
        assertThat(stubWorld.posts()).isEmpty();
    }

    @Test
    void aRefusedTokenOrEntityIsDeniedAndA401FetchesANewToken() {
        Player player = player(Fixtures.WEIGHTS);
        try (CapturedLogs logs = new CapturedLogs()) {
            stubWorld.entityAnswer(StubWorld.ORBITER, Answer.error(401, null));
            assertThat(player.turn(new TurnFrame(StubWorld.AREA, StubWorld.ORBITER, 1, 0.0))).isEqualTo(Outcome.DENIED);
            stubWorld.entity(StubWorld.ORBITER, 1, StubWorld.IDLE_ORBITER);
            stubWorld.intents(body -> Answer.error(403, "not controlled by orbital"));
            assertThat(turn(player)).isEqualTo(Outcome.DENIED);
            assertThat(logs.at(Level.ERROR)).hasSize(2)
                    .allSatisfy(message -> assertThat(message).startsWith("world refused orbital"));
        }
        assertThat(stubWorld.tokensIssued()).isEqualTo(2);
        assertThat(stubWorld.worldRequests().getLast().header("Authorization")).isEqualTo("Bearer token-2");
        assertThat(count(Outcome.DENIED)).isEqualTo(2.0);
    }

    @Test
    void aRefusedKeyIsDeniedAndNothingReachesWorld() {
        Player player = new Player(Fixtures.world(stubWorld.url(), Fixtures.token(stubWorld.url(), "wrong", testClock)),
                Fixtures.chooser(Fixtures.WEIGHTS, 1), Fixtures.props(stubWorld.url(), "ws://unused", Fixtures.KEY),
                new OutcomeCounters("orbital", meters, testClock));
        try (CapturedLogs logs = new CapturedLogs()) {
            assertThat(turn(player)).isEqualTo(Outcome.DENIED);
            assertThat(logs.at(Level.ERROR)).containsExactly(
                    "auth refused the service token: 401: check orbital's API key");
        }
        assertThat(stubWorld.worldRequests()).isEmpty();
    }

    @Test
    void anUnknownEntityIsNotFound() {
        stubWorld.entityAnswer(StubWorld.ORBITER, Answer.error(404, "no resource"));
        assertThat(turn(player(Fixtures.WEIGHTS))).isEqualTo(Outcome.NOT_FOUND);
    }

    @Test
    void aServerErrorOrAnUnreadableEntityIsAnError() {
        Player player = player(Fixtures.WEIGHTS);
        stubWorld.intents(body -> Answer.error(500, "boom"));
        assertThat(turn(player)).isEqualTo(Outcome.ERROR);
        stubWorld.entity(StubWorld.ORBITER, 1, "{\"entityKind\":\"npc\",\"prototype\":\"orbiter\","
                + "\"position\":{\"x\":1.0,\"y\":1.0},\"wings\":2}");
        assertThat(turn(player)).isEqualTo(Outcome.ERROR);
    }

    @Test
    void anUnreachableWorldIsReported() throws IOException {
        int closed;
        try (ServerSocket socket = new ServerSocket(0)) {
            closed = socket.getLocalPort();
        }
        Player player = Fixtures.player("http://127.0.0.1:" + closed, Fixtures.WEIGHTS, testClock, meters);
        assertThat(turn(player)).isEqualTo(Outcome.UNREACHABLE);
        assertThat(player.lastAccepted()).isEmpty();
    }

    @Test
    void neitherTheKeyNorTheTokenAppearsInTheLogs() throws IOException {
        int closed;
        try (ServerSocket socket = new ServerSocket(0)) {
            closed = socket.getLocalPort();
        }
        try (CapturedLogs logs = new CapturedLogs()) {
            Player player = player(Fixtures.WEIGHTS);
            turn(player);
            stubWorld.entityAnswer(StubWorld.ORBITER, Answer.error(401, null));
            turn(player);
            stubWorld.entity(StubWorld.ORBITER, 1, StubWorld.IDLE_ORBITER);
            for (int status : new int[] {403, 409, 422, 500}) {
                stubWorld.intents(body -> Answer.error(status, "rejected " + status));
                turn(player);
            }
            turn(Fixtures.player("http://127.0.0.1:" + closed, Fixtures.WEIGHTS, testClock, meters));

            assertThat(logs.lines()).isNotEmpty();
            assertThat(logs.lines()).noneSatisfy(line -> assertThat(line).contains(Fixtures.KEY));
            assertThat(logs.lines()).noneSatisfy(line -> assertThat(line).contains("token-"));
        }
    }
}
