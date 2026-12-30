package com.pessimisticit.scarcity.world.play;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.TestSupport;
import com.pessimisticit.scarcity.world.WorldTest;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Stash;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.seed.WorldIds;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * {@code POST /api/world/go} (docs/actions.md, "Going somewhere"), and the way up to a creature: the hero, 1 m/s and
 * 0.3 m in radius, in the test room, which nobody else plays in.
 */
class GoApiTest extends WorldTest {

    private static final String GOBLIN = "entity:00000000-0000-4000-8000-0000000000fe";
    private static final String ORC = "entity:00000000-0000-4000-8000-0000000000fd";
    private static final String WALL = "entity:00000000-0000-4000-8000-0000000000e1";
    private static final String PEBBLE = "item:00000000-0000-4000-8000-0000000000f1";
    private static final String NOBODY = "entity:00000000-0000-4000-8000-0000000000ff";
    private static final String TOKEN = TestSupport.userToken(SUB);
    /** Both radii. */
    private static final double BODIES = 0.5;

    @BeforeEach
    void alone() {
        jdbc.update("DELETE FROM resources WHERE parent_id = ?", WorldIds.ORBITER);
        jdbc.update("DELETE FROM resources WHERE id IN (?, ?)", WorldIds.ORBITER, WorldIds.PILLAR);
    }

    private void put(String id, String json) {
        Entity entity = WorldJson.MODEL.fromJson(json, Entity.class).withId(id);
        tx.executeWithoutResult(_ -> store.create(entity, WorldIds.AREA));
    }

    private void hero(double x, double y, double vision) {
        Entity hero = new Player("human", "hero").withPosition(new Position(x, y)).withMass(70_000.0).withRadius(0.3)
                .withSpeed(1.0).withVision(vision).withDamageable(true).withHp(10.0).withMaxHp(10.0)
                .withAttributes(new Attributes(0.1, 0.1, 0.1, 0.1))
                .withActions(List.of("step", "wait", "pick-up", "drop"))
                .withController(new Controller.User(SUB)).withId(HERO);
        tx.executeWithoutResult(_ -> store.create(hero, WorldIds.AREA));
    }

    /** A mob of radius 0.2 that stands still. */
    private void goblin(String id, double x, double y) {
        mob(id, x, y, 1.0, "{\"type\":\"wait\",\"params\":{\"duration\":1000.0}}");
    }

    /** One that goes to {@code to} and stays there. */
    private void walking(String id, double x, double y, double speed, Position to) {
        mob(id, x, y, speed, "{\"type\":\"step\",\"params\":{\"to\":{\"x\":" + to.x() + ",\"y\":" + to.y() + "}}}");
    }

    private void mob(String id, double x, double y, double speed, String action) {
        put(id, """
                {"resourceKind":"entity","entityKind":"mob","prototype":"goblin","name":"goblin",
                 "position":{"x":%s,"y":%s},"mass":30000.0,"speed":%s,"radius":0.2,
                 "damageable":true,"hp":5.0,"maxHp":5.0,"actions":["step","wait"],
                 "behaviour":{"kind":"repeat","actionSpec":%s}}""".formatted(x, y, speed, action));
    }

    private void wall(double x0, double y0, double x1, double y1) {
        Entity wall = Materials.standard().get("granite").wall(List.of(new Position(x0, y0), new Position(x1, y0),
                new Position(x1, y1), new Position(x0, y1))).withId(WALL);
        tx.executeWithoutResult(_ -> store.create(wall, WorldIds.AREA));
    }

    private HttpResponse<String> post(String body, String token) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/world/go"))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String to(double x, double y) {
        return "\"to\":{\"x\":" + x + ",\"y\":" + y + "}";
    }

    /** {@code distance} as JSON. */
    private static String upTo(String creature, String distance) {
        return "\"to\":\"" + creature + "\",\"distance\":" + distance;
    }

    private JsonNode go(String goal) throws Exception {
        HttpResponse<String> response = post("{\"entity\":\"" + HERO + "\"," + goal + "}", TOKEN);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return json(response);
    }

    /** Goes until it is over; the last answer. */
    private JsonNode walk(String goal) throws Exception {
        for (int i = 0; i < 30; i++) {
            JsonNode answer = go(goal);
            if (!answer.path("more").asBoolean()) {
                return answer;
            }
            assertThat(answer.has("ended")).isFalse();
        }
        throw new AssertionError("it never ends: " + goal);
    }

    private static void assertEnded(JsonNode answer, String why) {
        assertThat(answer.path("more").isBoolean()).isTrue();
        assertThat(answer.path("more").asBoolean()).isFalse();
        assertThat(answer.path("ended").asString()).as(answer.toString()).isEqualTo(why);
    }

    private double gap(String id) {
        return entity(HERO).position().distanceTo(entity(id).position()) - BODIES;
    }

    /** The params of each step the hero took. */
    private List<JsonNode> steps() throws Exception {
        List<JsonNode> steps = new ArrayList<>();
        for (JsonNode entry : json(get(port, "/api/world/log?area=" + WorldIds.AREA + "&limit=500", TOKEN))
                .path("entries")) {
            if (entry.path("kind").asString().equals("intent")) {
                steps.add(entry.path("actionSpec").path("params"));
            }
        }
        return steps;
    }

    @Test
    void toAPointItGoesTenSecondsAtATimeUntilItIsThere() throws Exception {
        hero(2.0, 2.0, 10.0);
        jdbc.update("UPDATE resources SET state = jsonb_set(state, '{speed}', '0.5') WHERE id = ?", HERO);
        JsonNode first = go(to(8.0, 2.0));
        assertThat(first.path("more").asBoolean()).isTrue();
        assertThat(first.path("time").asDouble()).isEqualTo(10.0);
        assertThat(first.path("area").asString()).isEqualTo(WorldIds.AREA);
        assertThat(first.path("version").asLong()).isEqualTo(resource(HERO).version());
        assertThat(entity(HERO).position()).isEqualTo(new Position(7.0, 2.0));
        assertThat(steps()).as("ordinary steps of a second").hasSize(10)
                .allSatisfy(step -> assertThat(step.properties()).hasSize(1));

        JsonNode last = go(to(8.0, 2.0));
        assertEnded(last, "arrived");
        assertThat(last.path("time").asDouble()).isEqualTo(12.0);
        assertThat(entity(HERO).position()).isEqualTo(new Position(8.0, 2.0));
    }

    @Test
    void whatItPassesOnTheWayIsSeen() throws Exception {
        hero(2.0, 2.0, 3.0);
        lying(1, "longsword", 5.0, 4.0);
        assertEnded(go(to(8.0, 2.0)), "arrived");
        assertThat(json(get(port, "/api/world/resources/" + STASH + 1, TOKEN)).path("remembered").asBoolean())
                .as("in sight from the middle of the way only").isTrue();
    }

    @Test
    void onceThereNoTimePassesAndNothingIsWritten() throws Exception {
        hero(2.0, 2.0, 10.0);
        goblin(GOBLIN, 3.5, 2.0);
        for (String goal : List.of(to(2.0, 2.0), upTo(GOBLIN, "1.0"), upTo(GOBLIN, "3"))) {
            JsonNode answer = go(goal);
            assertEnded(answer, "arrived");
            assertThat(answer.path("time").asDouble()).isZero();
            assertThat(answer.path("version").asLong()).isEqualTo(1);
        }
        assertThat(resource(HERO).version()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM area_log WHERE area_id = ?", Long.class, WorldIds.AREA))
                .isZero();
    }

    @Test
    void upToACreatureItStopsAtTheDistance() throws Exception {
        hero(2.0, 2.0, 10.0);
        goblin(GOBLIN, 7.0, 5.0);
        assertEnded(walk(upTo(GOBLIN, "2")), "arrived");
        assertThat(gap(GOBLIN)).isCloseTo(2.0, within(1e-6));
        assertEnded(walk(upTo(GOBLIN, "\"strike\"")), "arrived");
        assertThat(gap(GOBLIN)).as("nine tenths of a fist's reach").isCloseTo(0.27, within(1e-6));
    }

    @Test
    void itStopsAtTheDistanceWithBothOnTheMove() throws Exception {
        hero(1.0, 2.0, 10.0);
        walking(GOBLIN, 9.0, 2.0, 1.0, new Position(4.5, 2.0));
        JsonNode last = walk(upTo(GOBLIN, "3"));
        assertEnded(last, "arrived");
        assertThat(gap(GOBLIN)).isCloseTo(3.0, within(1e-6));
        assertThat(last.path("time").asDouble()).as("in the middle of its third second")
                .isCloseTo(2.25, within(1e-6));
    }

    @Test
    void itCatchesUpWithOneThatWalksAwayInWholeSteps() throws Exception {
        hero(1.0, 2.0, 10.0);
        walking(GOBLIN, 3.0, 2.0, 0.5, new Position(5.0, 2.0));
        go(upTo(GOBLIN, "0.5"));
        assertThat(entity(HERO).position().x()).as("it steps past where the goblin was near enough")
                .isEqualTo(2.0);
        JsonNode second = go(upTo(GOBLIN, "0.5"));
        assertThat(second.path("time").asDouble()).isEqualTo(2.0);
        assertThat(second.path("more").asBoolean() || gap(GOBLIN) <= 0.5 + 1e-6).isTrue();
        assertEnded(second.path("more").asBoolean() ? walk(upTo(GOBLIN, "0.5")) : second, "arrived");
        assertThat(gap(GOBLIN)).isCloseTo(0.5, within(1e-6));
    }

    @Test
    void nearEnoughCountsOnlyWithNoWallBetween() throws Exception {
        hero(2.0, 2.0, 20.0);
        wall(2.6, 0.0, 2.8, 3.0);
        goblin(GOBLIN, 3.5, 2.0);
        JsonNode first = go(upTo(GOBLIN, "2"));
        assertThat(first.path("time").asDouble()).as("it doesn't stand where it could reach over").isPositive();
    }

    @Test
    void aThrowStopsWithinTheRangeOfWhatIsThrown() throws Exception {
        hero(1.0, 1.0, 20.0);
        goblin(GOBLIN, 9.0, 7.0);
        Item pebble = WorldJson.MODEL.fromJson(JSON.readTree("""
                {"resourceKind":"item","prototype":"pebble","name":"pebble","measure":"count","count":5.0,
                 "mass":150.0}"""), Item.class).withId(PEBBLE);
        tx.executeWithoutResult(_ -> store.create(pebble, HERO));
        double range = json(get(port, "/api/world/odds/throw?thrower=" + HERO + "&target=" + GOBLIN + "&item="
                + PEBBLE, TOKEN)).path("range").asDouble();
        assertThat(gap(GOBLIN)).isGreaterThan(range);
        String goal = upTo(GOBLIN, "\"throw\"") + ",\"item\":\"" + PEBBLE + "\"";
        assertEnded(walk(goal), "arrived");
        assertThat(gap(GOBLIN)).as("no nearer than it goes on to, and in range").isBetween(0.9 * range - 1e-6, range);
        assertThat(post("{\"entity\":\"" + HERO + "\"," + goal.replace("f1\"", "f2\"") + "}", TOKEN).statusCode())
                .as("not one it carries").isEqualTo(422);
    }

    private static final String STASH = "entity:00000000-0000-4000-8000-0000000000b";
    private static final String LOOT = "item:00000000-0000-4000-8000-0000000000b";

    /** {@code prototype}, the {@code number}th thing on the ground. */
    private void lying(int number, String prototype, double x, double y) {
        Entity stash = Stash.at(new Position(x, y)).withId(STASH + number);
        Item item = ItemPrototypes.standard().get(prototype).withId(LOOT + number);
        tx.executeWithoutResult(_ -> {
            store.create(stash, WorldIds.AREA);
            store.create(item, STASH + number);
        });
    }

    /** The prototypes of what the hero carries. */
    private List<String> carried() {
        return jdbc.queryForList("SELECT state->>'prototype' FROM resources WHERE parent_id = ? ORDER BY 1",
                String.class, HERO);
    }

    @Test
    void onItsWayItPicksUpWhatIsWantedAndGoesOn() throws Exception {
        hero(2.0, 2.0, 10.0);
        lying(1, "dart", 4.0, 2.5);
        lying(2, "longsword", 4.2, 1.6);
        lying(3, "potion-of-healing", 6.0, 2.0);
        JsonNode last = walk(to(6.0, 2.0) + ",\"pickUp\":[\"throwable\",\"potion\"]");
        assertEnded(walk(to(6.0, 2.0)), "arrived");
        assertThat(carried()).containsExactly("dart", "potion-of-healing");
        assertThat(last.path("time").asDouble()).as("four seconds' walk, and each takes its second").isEqualTo(6.0);
    }

    @Test
    void itPicksNothingUpUnaskedOrWithAMobInSight() throws Exception {
        hero(2.0, 2.0, 10.0);
        lying(1, "dart", 2.5, 2.0);
        walk(to(3.0, 2.0));
        assertThat(carried()).isEmpty();
        goblin(GOBLIN, 7.0, 7.0);
        go(to(2.8, 2.0));
        go(to(2.5, 2.0) + ",\"pickUp\":[\"throwable\"]");
        assertThat(carried()).isEmpty();
    }

    @Test
    void itCollectsAllThereIsButWhatWasPutDown() throws Exception {
        hero(2.0, 2.0, 10.0);
        lying(1, "dart", 4.0, 2.0);
        lying(2, "potion-of-healing", 6.0, 5.0);
        lying(3, "longsword", 3.0, 4.0);
        String collect = "\"to\":\"loot\",\"pickUp\":[\"throwable\",\"potion\"]";
        assertThat(way("&to=loot&pickUp=throwable,potion").path("length").asDouble()).isEqualTo(2.0);
        assertEnded(walk(collect), "nothing-left");
        assertThat(carried()).containsExactly("dart", "potion-of-healing");

        String dart = jdbc.queryForObject(
                "SELECT id FROM resources WHERE parent_id = ? AND state->>'prototype' = 'dart'", String.class, HERO);
        postIntent("{\"entity\":\"" + HERO + "\",\"actionSpec\":{\"type\":\"drop\",\"params\":{\"item\":\"" + dart
                + "\"}}}", TOKEN);
        assertEnded(walk(collect), "nothing-left");
        assertThat(carried()).containsExactly("potion-of-healing");
        assertRefused(400, "{\"entity\":\"" + HERO + "\",\"to\":\"loot\"}", TOKEN);
    }

    @Test
    void toAPointWithAMobInSightItIsOneStep() throws Exception {
        hero(2.0, 2.0, 10.0);
        goblin(GOBLIN, 7.0, 7.0);
        assertThat(way("&x=6&y=2").path("oneStep").asBoolean()).isTrue();
        assertThat(way("&x=6&y=2").path("length").asDouble()).isEqualTo(1.0);
        JsonNode answer = go(to(6.0, 2.0));
        assertEnded(answer, "one-step");
        assertThat(answer.path("time").asDouble()).isEqualTo(1.0);
    }

    @Test
    void aMobThatComesIntoSightEndsIt() throws Exception {
        hero(2.0, 2.0, 10.0);
        wall(3.0, 0.0, 3.2, 3.0);
        goblin(GOBLIN, 4.5, 1.0);
        // From then on the area is shown as the hero sees it.
        assertThat(postIntent(waitIntent(HERO, 1.0), TOKEN).statusCode()).isEqualTo(200);
        JsonNode last = walk(to(2.0, 7.0));
        assertEnded(last, "mob-in-sight");
        assertThat(last.path("mob").asString()).isEqualTo(GOBLIN);
        assertThat(entity(HERO).position().y()).isGreaterThan(3.0).isLessThan(7.0);
    }

    @Test
    void aStepThatIsCutShortEndsIt() throws Exception {
        hero(2.0, 2.0, 10.0);
        goblin(GOBLIN, 8.0, 2.0);
        walking(ORC, 2.9, 3.3, 1.5, new Position(2.9, 0.5));
        JsonNode answer = go(upTo(GOBLIN, "1"));
        assertEnded(answer, "cut-short");
        assertThat(answer.path("time").asDouble()).isPositive().isLessThan(1.0);
    }

    @Test
    void withNoWayThereItTakesNoTime() throws Exception {
        hero(2.0, 2.0, 10.0);
        wall(2.6, 0.0, 2.8, 8.0);
        JsonNode answer = go(to(5.0, 2.0));
        assertEnded(answer, "no-way");
        assertThat(answer.path("time").asDouble()).isZero();
    }

    /** The hero saw the goblin at (4.5, 1), then went behind the wall. */
    private void goblinRemembered() throws Exception {
        hero(2.0, 5.0, 10.0);
        wall(3.0, 0.0, 3.2, 3.0);
        goblin(GOBLIN, 4.5, 1.0);
        assertThat(postIntent("{\"entity\":\"" + HERO + "\",\"actionSpec\":{\"type\":\"step\",\"params\":{"
                + to(2.0, 2.0) + "}}}", TOKEN).statusCode()).isEqualTo(200);
        assertThat(json(get(port, "/api/world/resources/" + GOBLIN, TOKEN)).path("remembered").asBoolean()).isTrue();
    }

    @Test
    void oneOnlyRememberedIsWalkedToWhereItWasSeenAndNeverTracked() throws Exception {
        goblinRemembered();
        JsonNode before = way("&to=" + GOBLIN + "&distance=1");
        // It truly stands somewhere else by now, still out of sight.
        jdbc.update("UPDATE resources SET state = jsonb_set(state, '{position}', '{\"x\":3.6,\"y\":0.8}') WHERE id = ?",
                GOBLIN);
        assertThat(way("&to=" + GOBLIN + "&distance=1")).isEqualTo(before);
        int stepsBefore = steps().size();
        go(upTo(GOBLIN, "1"));
        assertThat(steps()).as("the engine isn't told whom it goes to").noneMatch(step -> step.has("upTo"));
        assertThat(steps().get(stepsBefore).path("to")).isEqualTo(stepToward(before.path("legs").path(0)));
    }

    /** A metre from (2, 2) toward {@code leg}, as JSON. */
    private static JsonNode stepToward(JsonNode leg) {
        Position end = new Position(leg.path("x").asDouble(), leg.path("y").asDouble());
        return WorldJson.MODEL.toTree(new Position(2.0, 2.0).toward(end, 1.0));
    }

    @Test
    void oneThatIsntWhereItWasLastSeenIsGone() throws Exception {
        goblinRemembered();
        jdbc.update("DELETE FROM resources WHERE id = ?", GOBLIN);
        JsonNode last = walk(upTo(GOBLIN, "\"strike\""));
        assertEnded(last, "gone");
        assertThat(last.path("time").asDouble()).as("it had to go and look").isGreaterThan(3.0);
        assertEnded(go(upTo(NOBODY, "1")), "gone");
        assertThat(way("&to=" + NOBODY + "&distance=1").isNull()).isTrue();
    }

    @Test
    void oneSeenAgainOnTheWayIsWalkedUpTo() throws Exception {
        goblinRemembered();
        JsonNode last = walk(upTo(GOBLIN, "\"strike\""));
        assertEnded(last, "arrived");
        assertThat(gap(GOBLIN)).isCloseTo(0.27, within(1e-6));
    }

    @Test
    void nearEnoughToWhereItWasLastSeenItIsOutOfSight() throws Exception {
        hero(2.0, 2.0, 3.0);
        goblin(GOBLIN, 4.5, 2.0);
        assertThat(postIntent("{\"entity\":\"" + HERO + "\",\"actionSpec\":{\"type\":\"step\",\"params\":{"
                + to(1.0, 2.0) + "}}}", TOKEN).statusCode()).isEqualTo(200);
        assertEnded(go(upTo(GOBLIN, "8")), "out-of-sight");
    }

    private JsonNode way(String query) throws Exception {
        HttpResponse<String> response = get(port, "/api/world/way?entity=" + HERO + query, TOKEN);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return json(response).path("way");
    }

    @Test
    void theWayUpToACreatureEndsWhereTheWalkDoes() throws Exception {
        hero(2.0, 2.0, 10.0);
        goblin(GOBLIN, 7.0, 2.0);
        JsonNode way = way("&to=" + GOBLIN + "&distance=1");
        assertThat(way.path("legs")).hasSize(1);
        assertThat(way.path("legs").path(0).path("x").asDouble()).isCloseTo(5.5, within(1e-9));
        assertThat(way.path("length").asDouble()).isCloseTo(3.5, within(1e-9));
        assertThat(way.path("oneStep").asBoolean()).isFalse();
        assertThat(way("&to=" + GOBLIN + "&distance=8").path("legs")).as("near enough").isEmpty();
        for (String query : List.of("&to=" + GOBLIN, "&to=" + GOBLIN + "&distance=far",
                "&to=" + GOBLIN + "&distance=-1", "&to=" + GOBLIN + "&distance=throw")) {
            assertThat(get(port, "/api/world/way?entity=" + HERO + query, TOKEN).statusCode()).as(query)
                    .isEqualTo(400);
        }
    }

    private void assertRefused(int status, String body, String token) throws Exception {
        HttpResponse<String> response = post(body, token);
        assertThat(response.statusCode()).as(body + " " + response.body()).isEqualTo(status);
    }

    @Test
    void eachRefusalHasItsStatusAndWritesNothing() throws Exception {
        hero(2.0, 2.0, 10.0);
        goblin(GOBLIN, 7.0, 2.0);
        String me = "{\"entity\":\"" + HERO + "\",";
        assertRefused(401, me + to(5.0, 2.0) + "}", null);
        for (String bad : List.of("\"x\":1", "\"to\":5", "\"to\":{\"x\":1.0}", "\"to\":\"" + GOBLIN + "\"",
                upTo(GOBLIN, "\"far\""), upTo(GOBLIN, "\"2\""), upTo(GOBLIN, "-1"), upTo(GOBLIN, "\"throw\""),
                upTo(GOBLIN, "1") + ",\"item\":\"" + PEBBLE + "\"", to(5.0, 2.0) + ",\"distance\":1",
                to(5.0, 2.0) + ",\"speed\":1")) {
            assertRefused(400, me + bad + "}", TOKEN);
        }
        assertRefused(400, "not json", TOKEN);
        assertRefused(403, me + to(5.0, 2.0) + "}", STRANGER);
        assertRefused(403, me + to(2.0, 2.0) + "}", STRANGER);
        assertRefused(404, "{\"entity\":\"" + NOBODY + "\"," + to(5.0, 2.0) + "}", TOKEN);
        assertRefused(404, "{\"entity\":\"" + WorldIds.AREA + "\"," + to(5.0, 2.0) + "}", TOKEN);
        assertRefused(409, me + "\"ifVersion\":7," + to(5.0, 2.0) + "}", TOKEN);
        assertRefused(409, me + "\"ifVersion\":7," + to(2.0, 2.0) + "}", TOKEN);
        assertRefused(422, me + upTo(HERO, "1") + "}", TOKEN);
        assertRefused(422, me + upTo(GOBLIN, "\"throw\"") + ",\"item\":\"" + PEBBLE + "\"}", TOKEN);
        assertThat(resource(HERO).version()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM area_log WHERE area_id = ?", Long.class, WorldIds.AREA))
                .isZero();
    }
}
