package com.pessimisticit.scarcity.world.play;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.pathfinding.Pathfinder;
import com.pessimisticit.scarcity.world.TestSupport;
import com.pessimisticit.scarcity.world.WorldTest;
import com.pessimisticit.scarcity.world.db.AreaRepository;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.seed.WorldIds;
import java.net.http.HttpResponse;
import java.util.Comparator;
import java.util.List;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** {@code GET /api/world/way} (docs/actions.md, "The way to a point"), for the hero at (2, 2) in the test room. */
class WayApiTest extends WorldTest {

    private static final String WALL = "entity:00000000-0000-4000-8000-0000000000e1";
    private static final String GOBLIN = "entity:00000000-0000-4000-8000-0000000000fe";
    private static final String OTHER_WALL = "entity:00000000-0000-4000-8000-0000000000e2";

    @Autowired private AreaRepository areaRepository;

    @BeforeEach
    void hero() throws Exception {
        insertHero();
        BATCHES.clear();
    }

    private HttpResponse<String> way(String query, String token) throws Exception {
        return get(port, "/api/world/way" + query, token);
    }

    private static String to(String entity, String x, String y) {
        return "?entity=" + entity + "&x=" + x + "&y=" + y;
    }

    private JsonNode wayTo(double x, double y, String token) throws Exception {
        HttpResponse<String> response = way(to(HERO, Double.toString(x), Double.toString(y)), token);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        assertThat(json(response).has("way")).as(response.body()).isTrue();
        return json(response).path("way");
    }

    private void insertWall(String id, double x0, double y0, double x1, double y1) {
        Entity wall = Materials.standard().get("granite").wall(List.of(new Position(x0, y0), new Position(x1, y0),
                new Position(x1, y1), new Position(x0, y1))).withId(id);
        tx.executeWithoutResult(_ -> store.create(wall, WorldIds.AREA));
    }

    @Test
    void roundACornerItHasTheLegsAndTheirLengthAndChangesNothing() throws Exception {
        insertWall(WALL, 3.0, 0.5, 3.2, 3.0);
        long version = resource(HERO).version();

        JsonNode way = wayTo(4.0, 2.0, TestSupport.validToken());

        JsonNode legs = way.path("legs");
        assertThat(legs.size()).isGreaterThan(1);
        assertThat(legs.path(legs.size() - 1).path("x").asDouble()).isEqualTo(4.0);
        assertThat(legs.path(legs.size() - 1).path("y").asDouble()).isEqualTo(2.0);
        double length = 0.0;
        Position at = new Position(2.0, 2.0);
        for (JsonNode leg : legs) {
            Position end = new Position(leg.path("x").asDouble(), leg.path("y").asDouble());
            length += at.distanceTo(end);
            at = end;
        }
        assertThat(way.path("length").asDouble()).isEqualTo(length).isGreaterThan(2.0);
        assertThat(resource(HERO).version()).isEqualTo(version);
        assertThat(BATCHES).isEmpty();
    }

    @Test
    void toWhereItStandsThereAreNoLegs() throws Exception {
        JsonNode way = wayTo(2.0, 2.0, TestSupport.validToken());
        assertThat(way.path("legs").isArray()).isTrue();
        assertThat(way.path("legs")).isEmpty();
        assertThat(way.path("length").asDouble()).isZero();
    }

    @Test
    void noWayAndAPointInRockAreOrdinaryAnswers() throws Exception {
        insertWall(WALL, 3.0, -1.0, 3.2, 50.0);
        insertWall(OTHER_WALL, 0.5, 3.0, 1.5, 4.0);
        String token = TestSupport.validToken();
        assertThat(wayTo(4.0, 2.0, token).isNull()).as("walled off").isTrue();
        assertThat(wayTo(1.0, 3.5, token).isNull()).as("in rock").isTrue();
        assertThat(wayTo(1e300, -1e300, token).isNull()).as("outside").isTrue();
    }

    @Test
    void anyoneSignedInMayAskAsForTheOdds() throws Exception {
        String somebodyElse = TestSupport.userToken("00000000-0000-4000-8000-0000000000bb");
        assertThat(wayTo(3.0, 2.0, somebodyElse)).isEqualTo(wayTo(3.0, 2.0, TestSupport.validToken()));
        assertThat(way(to(HERO, "3", "2"), null).statusCode()).isEqualTo(401);
    }

    @Test
    void eachRefusalHasItsStatus() throws Exception {
        String token = TestSupport.validToken();
        assertThat(way(to("entity:00000000-0000-4000-8000-0000000000ff", "3", "2"), token).statusCode()).isEqualTo(404);
        assertThat(way(to(WorldIds.AREA, "3", "2"), token).statusCode()).isEqualTo(404);
        assertThat(way(to(WorldIds.PILLAR, "3", "2"), token).statusCode()).as("can't step").isEqualTo(422);
        for (String x : List.of("NaN", "Infinity", "east")) {
            assertThat(way(to(HERO, x, "2"), token).statusCode()).as(x).isEqualTo(400);
        }
        HttpResponse<String> missing = way("?entity=" + HERO + "&x=3", token);
        assertThat(missing.statusCode()).isEqualTo(400);
        assertThat(json(missing).path("error").asText()).isEqualTo("y is required");
    }

    /** The hero waits: from then on the area is shown as it sees it, what was put in it before included. */
    private void look() throws Exception {
        HttpResponse<String> waited = postIntent(waitIntent(HERO, 1.0), TestSupport.userToken(SUB));
        assertThat(waited.statusCode()).as(waited.body()).isEqualTo(200);
    }

    private boolean isShown(String id) throws Exception {
        return get(port, "/api/world/resources/" + id, TestSupport.validToken()).statusCode() == 200;
    }

    /** The way as it would be if the whole area were known. */
    private List<Position> trueWay(double x, double y) {
        return tx.execute(_ -> new Pathfinder(areaRepository.load(WorldIds.AREA).view(), HERO)
                .path(new Position(x, y))).orElseThrow();
    }

    private static List<Position> legs(JsonNode way) {
        return StreamSupport.stream(way.path("legs").spliterator(), false)
                .map(leg -> new Position(leg.path("x").asDouble(), leg.path("y").asDouble())).toList();
    }

    @Test
    void itTellsOfNoWallOrCreatureThatNobodyHasSeen() throws Exception {
        insertWall(WALL, 3.0, 0.5, 3.2, 3.0);
        String token = TestSupport.validToken();
        List<Position> open = legs(wayTo(4.5, 1.9, token));
        // Behind the wall, on the way: a block, and a goblin beside it.
        insertWall(OTHER_WALL, 3.8, 2.5, 4.0, 2.7);
        Entity goblin = Prototypes.standard().get("goblin").withPosition(new Position(4.1, 2.4)).withId(GOBLIN);
        tx.executeWithoutResult(_ -> store.create(goblin, WorldIds.AREA));
        look();

        assertThat(isShown(WALL)).isTrue();
        assertThat(isShown(OTHER_WALL)).isFalse();
        assertThat(isShown(GOBLIN)).isFalse();
        assertThat(trueWay(4.5, 1.9)).as("they are in the way").isNotEqualTo(open);
        assertThat(legs(wayTo(4.5, 1.9, token))).isEqualTo(open);
        assertThat(way(to(GOBLIN, "2", "2"), token).statusCode()).as("as if it didn't exist").isEqualTo(404);
    }

    @Test
    void onALevelOnlySeenFloorHasAWayAndUnseenFloorAnswersAsRock() throws Exception {
        JsonNode made = json(postGame("{\"profile\":\"descent\",\"options\":{\"character\":{\"race\":\"human\","
                + "\"characterClass\":\"fighter\",\"background\":\"adventurer\"}}}", TestSupport.userToken(SUB)));
        String player = made.path("entity").asString();
        String token = TestSupport.userToken(SUB);
        Position start = entity(player).position();
        List<Cell> floor = resource(made.path("area").asString()).children().stream()
                .filter(id -> id.startsWith("cell:"))
                .map(id -> (Cell) resource(id)).filter(cell -> cell.kind().open())
                .sorted(Comparator.comparingDouble(cell -> cell.position().distanceTo(start))).toList();
        int hidden = 0;
        int reached = 0;
        // From next to the character to the far end of the level.
        for (int i = 0; i < floor.size(); i += floor.size() / 20) {
            Cell cell = floor.get(i);
            Position middle = cell.position();
            JsonNode way = json(way(to(player, Double.toString(middle.x()), Double.toString(middle.y())), token))
                    .path("way");
            if (!isShown(cell.id())) {
                hidden++;
                assertThat(way.isNull()).as("unseen floor at " + middle).isTrue();
            } else if (!way.isNull()) {
                reached++;
            }
        }
        assertThat(hidden).isPositive();
        assertThat(reached).isPositive();
    }
}
