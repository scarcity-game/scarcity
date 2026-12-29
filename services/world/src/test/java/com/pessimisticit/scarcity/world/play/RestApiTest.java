package com.pessimisticit.scarcity.world.play;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.TestSupport;
import com.pessimisticit.scarcity.world.WorldTest;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.Rest;
import com.pessimisticit.scarcity.world.seed.WorldIds;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** {@code POST /api/world/rest} (docs/actions.md, "Resting until whole"): the hero in an empty test room. */
class RestApiTest extends WorldTest {

    private static final String GOBLIN = "entity:00000000-0000-4000-8000-0000000000fe";
    private static final String NOBODY = "entity:00000000-0000-4000-8000-0000000000ff";
    private static final String TOKEN = TestSupport.userToken(SUB);
    private static final String ME = "{\"entity\":\"" + HERO + "\"}";

    @BeforeEach
    void alone() {
        jdbc.update("DELETE FROM resources WHERE parent_id = ?", WorldIds.ORBITER);
        jdbc.update("DELETE FROM resources WHERE id IN (?, ?)", WorldIds.ORBITER, WorldIds.PILLAR);
    }

    /** At (2, 2), with {@code hp} of its 10; it sees 4 m. */
    private Creature hero(double hp) {
        Creature hero = (Creature) new Player("human", "hero").withPosition(new Position(2.0, 2.0)).withMass(70_000.0)
                .withRadius(0.3).withSpeed(1.0).withVision(4.0).withDamageable(true).withHp(hp).withMaxHp(10.0)
                .withAttributes(new Attributes(1.0, 1.0, 1.0, 1.0)).withController(new Controller.User(SUB))
                .withActions(List.of("step", "wait", "rest")).asOf(0.0).withId(HERO);
        tx.executeWithoutResult(_ -> store.create(hero, WorldIds.AREA));
        return hero;
    }

    /** Waits until 5, then does {@code action} again and again. */
    private void goblin(double x, double y, String action) {
        Entity goblin = WorldJson.MODEL.fromJson("""
                {"resourceKind":"entity","entityKind":"mob","prototype":"goblin","name":"goblin",
                 "position":{"x":%s,"y":%s},"mass":30000.0,"speed":1.0,"radius":0.2,
                 "damageable":true,"hp":5.0,"maxHp":5.0,"actions":["step","wait","yell","strike"],
                 "actionInProgress":{"type":"wait","params":{"duration":5.0},"start":0.0,"end":5.0,"timing":"none",
                                     "seq":1},
                 "behaviour":{"kind":"repeat","actionSpec":%s}}""".formatted(x, y, action), Entity.class)
                .withAttributes(new Attributes(5.0, 20.0, 1.0, 1.0)).withId(GOBLIN);
        tx.executeWithoutResult(_ -> store.create(goblin, WorldIds.AREA));
    }

    private HttpResponse<String> post(String body, String token) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/world/rest"))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode rest() throws Exception {
        HttpResponse<String> response = post(ME, TOKEN);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return json(response);
    }

    private static void assertEnded(JsonNode answer, String why) {
        assertThat(answer.path("more").isBoolean()).isTrue();
        assertThat(answer.path("more").asBoolean()).isFalse();
        assertThat(answer.path("ended").asString()).as(answer.toString()).isEqualTo(why);
    }

    private void assertNothingWritten() {
        assertThat(resource(HERO).version()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM area_log WHERE area_id = ?", Long.class, WorldIds.AREA))
                .isZero();
    }

    @Test
    void itGoesOnAMinuteAtATimeUntilTheMomentItIsWhole() throws Exception {
        double needed = hero(5.0).secondsUntilWhole().orElseThrow();
        assertThat(needed).isGreaterThan(Rest.MAX_DURATION);
        JsonNode answer = rest();
        assertThat(answer.path("time").asDouble()).isEqualTo(Rest.MAX_DURATION);
        assertThat(answer.path("area").asString()).isEqualTo(WorldIds.AREA);
        assertThat(answer.path("version").asLong()).isEqualTo(resource(HERO).version());
        for (int i = 0; i < 50 && answer.path("more").asBoolean(); i++) {
            assertThat(answer.has("ended")).isFalse();
            answer = rest();
        }
        assertEnded(answer, "whole");
        assertThat(answer.path("time").asDouble()).isCloseTo(needed, within(1e-6));
        assertThat(entity(HERO).hp()).isEqualTo(10.0);
    }

    @Test
    void oneThatIsWholeTakesNoTimeAndWritesNothing() throws Exception {
        hero(10.0);
        JsonNode answer = rest();
        assertEnded(answer, "whole");
        assertThat(answer.path("time").asDouble()).isZero();
        assertThat(answer.path("version").asLong()).isEqualTo(1);
        assertNothingWritten();
    }

    @Test
    void beingHurtEndsIt() throws Exception {
        hero(5.0);
        goblin(2.55, 2.0, "{\"type\":\"strike\",\"params\":{\"target\":\"" + HERO + "\"}}");
        JsonNode answer = rest();
        // A blow that misses only cuts it short.
        for (int i = 0; i < 50 && answer.path("ended").asString().equals("cut-short"); i++) {
            answer = rest();
        }
        assertEnded(answer, "hurt");
        assertThat(answer.has("mob")).as("it was in sight all along").isFalse();
    }

    @Test
    void aMobThatComesIntoSightEndsIt() throws Exception {
        hero(5.0);
        goblin(9.0, 2.0, "{\"type\":\"step\",\"params\":{\"to\":{\"x\":4.0,\"y\":2.0}}}");
        JsonNode answer = rest();
        assertEnded(answer, "mob-in-sight");
        assertThat(answer.path("mob").asString()).isEqualTo(GOBLIN);
        assertThat(answer.path("time").asDouble()).isGreaterThan(5.0).isLessThan(Rest.MAX_DURATION);
    }

    @Test
    void aNoiseCutsItShort() throws Exception {
        hero(5.0);
        goblin(9.0, 2.0, "{\"type\":\"yell\",\"params\":{}}");
        JsonNode answer = rest();
        assertEnded(answer, "cut-short");
        assertThat(answer.path("time").asDouble()).isEqualTo(5.0);
    }

    private void assertRefused(int status, String body, String token) throws Exception {
        HttpResponse<String> response = post(body, token);
        assertThat(response.statusCode()).as(body + " " + response.body()).isEqualTo(status);
    }

    @Test
    void eachRefusalHasItsStatusAndWritesNothing() throws Exception {
        hero(5.0);
        assertRefused(401, ME, null);
        assertRefused(400, "not json", TOKEN);
        assertRefused(400, "{}", TOKEN);
        assertRefused(400, ME.replace("}", ",\"duration\":5}"), TOKEN);
        assertRefused(403, ME, STRANGER);
        assertRefused(404, "{\"entity\":\"" + NOBODY + "\"}", TOKEN);
        assertRefused(409, ME.replace("}", ",\"ifVersion\":7}"), TOKEN);
        assertNothingWritten();
    }

    @Test
    void oneThatIsWholeIsRefusedAsAnyOther() throws Exception {
        hero(10.0);
        assertRefused(403, ME, STRANGER);
        assertRefused(409, ME.replace("}", ",\"ifVersion\":7}"), TOKEN);
    }
}
