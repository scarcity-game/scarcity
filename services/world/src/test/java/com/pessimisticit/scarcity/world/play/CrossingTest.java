package com.pessimisticit.scarcity.world.play;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.TestSupport;
import com.pessimisticit.scarcity.world.WorldTest;
import com.pessimisticit.scarcity.resourcemodel.ChangeBatch;
import com.pessimisticit.scarcity.resourcemodel.TurnNotice;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import tools.jackson.databind.JsonNode;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Placeholder;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.seed.Levels;
import com.pessimisticit.scarcity.world.seed.WorldIds;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Taking stairs makes the level below, then carries the traveller there and back (#168). */
class CrossingTest extends WorldTest {

    private static final String STAIRS = "entity:00000000-0000-4000-8000-000000000020";

    private String token() {
        return TestSupport.userToken(SUB);
    }

    private void setUp() throws Exception {
        insertHero();
        Entity hero = entity(HERO).withActions(List.of("step", "wait", "traverse"));
        Entity stairs = Stairs.down("stairs").withPosition(new Position(2.5, 2.0));
        tx.executeWithoutResult(s -> {
            store.update(hero);
            store.create(stairs.withId(STAIRS), WorldIds.AREA);
        });
    }

    private JsonNode traverse(String entity, String stairs) throws Exception {
        String body = "{\"entity\":\"" + entity + "\",\"actionSpec\":{\"type\":\"traverse\",\"params\":{\"stairs\":\""
                + stairs + "\"}}}";
        var response = postIntent(body, token());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return json(response);
    }

    /** The level's mouse, played by microbe. */
    private String mouseIn(String areaId) {
        return store.children(areaId, ResourceKind.ENTITY, 0, 50).items()
                .stream().filter(e -> ((Entity) e).prototype().equals("mouse")).findFirst().orElseThrow().id();
    }

    private void mouseWaits(String mouse) throws Exception {
        var response = postIntent(waitIntent(mouse, 1.0), TestSupport.serviceToken("microbe"));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    }

    /**
     * The hero starts the stairs; the orbiter's wait of one time unit lets them end. The warm-up of
     * the level below stops for its idle mouse (#190); the mouse's wait lets the hero arrive.
     */
    private void crossFirst() throws Exception {
        traverse(HERO, STAIRS);
        var response = postIntent(waitIntent(WorldIds.ORBITER, 1.0), ORBITAL);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        String below = store.areaOf(((Stairs) entity(STAIRS)).to()).orElseThrow();
        assertThat(store.exists(HERO)).as("the hero is still on its way").isFalse();
        mouseWaits(mouseIn(below));
    }

    @Test
    void theFirstCrossingMakesTheLevelAndTheTravellerArrivesInIt() throws Exception {
        setUp();
        crossFirst();

        assertThat(store.exists(HERO)).isTrue();
        String below = store.areaOf(HERO).orElseThrow();
        assertThat(below).isNotEqualTo(WorldIds.AREA);
        Area level = (Area) resource(below);
        assertThat(level.depth()).isEqualTo(1);
        assertThat(level.time()).as("the area has caught up to the game").isEqualTo(area().time());
        Stairs down = (Stairs) entity(STAIRS);
        Entity pair = entity(down.to());
        assertThat(pair).isInstanceOf(Stairs.class);
        assertThat(((Stairs) pair).to()).isEqualTo(STAIRS);
        assertThat(store.areaOf(down.to())).contains(below);
        assertThat(down.toArea()).as("the stairs name the level they lead to (#235)").isEqualTo(below);
        assertThat(((Stairs) pair).toArea()).as("and the pair names the level above").isEqualTo(WorldIds.AREA);
        assertThat(entity(HERO).position()).isEqualTo(pair.position());
        assertThat(entity(HERO).controller()).isNotNull();
        var items = store.children(below, ResourceKind.ENTITY, 0, 50).items();
        assertThat(items).as("the placeholder is gone").noneMatch(Placeholder.class::isInstance);
        assertThat(items).as("stairs up and down").filteredOn(Stairs.class::isInstance).hasSize(2);
        assertThat(items).as("a mouse").anyMatch(e -> ((Entity) e).prototype().equals("mouse"));
        assertThat(items).as("generated walls").filteredOn(e -> ((Entity) e).prototype().equals("wall"))
                .hasSizeGreaterThan(4);
        assertThat(store.children(below, ResourceKind.CELL, 0, 50).total())
                .as("the level's cells (#353)").isGreaterThan(4);
    }

    @Test
    void theMadeLevelsLogBeginsWithHowItWasMade() throws Exception {
        setUp();
        crossFirst();

        String below = store.areaOf(HERO).orElseThrow();
        var response = get(port, "/api/world/log?area=" + below + "&limit=2", ORBITAL);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        var entries = json(response).path("entries");
        var first = entries.get(0);
        assertThat(first.path("seq").asLong()).isEqualTo(1L);
        assertThat(first.path("kind").asText()).isEqualTo("snapshot");
        // The level's strategy is its first draw (#312): squares with rooms, a tiling with caves, or
        // squares or rhombille with a maze (#422); its wall material the second, then its size, cell
        // side (#395), outline and openness.
        String way = first.path("generation").path("tessellation").path("type").asText();
        String generator = first.path("generation").path("generator").path("type").asText();
        assertThat(Levels.STRATEGIES).as("the tiling and generator are a strategy")
                .contains(generator.equals("maze") ? way + "-maze" : way);
        if (!generator.equals("maze")) {
            assertThat(generator).isEqualTo(way.equals("squares") ? "rooms-and-corridors" : "cave");
        }
        var draws = first.path("draws");
        assertThat(draws.get(0).path("for").asText()).isEqualTo("level.strategy");
        assertThat(draws.get(1).path("for").asText()).isEqualTo("level.material");
        assertThat(draws.get(2).path("for").asText()).isEqualTo("level.width");
        assertThat(draws.get(3).path("for").asText()).isEqualTo("level.height");
        assertThat(draws.get(4).path("for").asText()).isEqualTo("level.cellSide");
        // Its outline (#387), then its openness, a Voronoi level's relaxation rounds (#424), then the
        // outline's own draws (a polygon's sides, a star's vertices), then the layout's.
        assertThat(draws.get(5).path("for").asText()).isEqualTo("level.outline");
        assertThat(draws.get(6).path("for").asText())
                .isEqualTo(generator.equals("maze") ? "level.openness.loops"
                        : way.equals("squares") ? "level.openness.roomSides" : "level.openness.fill");
        int layout = 7;
        if (way.equals("voronoi")) {
            assertThat(draws.get(layout).path("for").asText()).isEqualTo("level.relaxations");
            assertThat(first.path("generation").path("tessellation").path("params").path("relaxations").asInt())
                    .isEqualTo(draws.get(layout).path("value").asInt());
            layout++;
        }
        String outline = first.path("generation").path("outline").path("type").asText();
        assertThat(outline).isIn("polygon", "star");
        assertThat(draws.get(layout).path("for").asText())
                .isEqualTo(outline.equals("star") ? "outline.vertices" : "outline.sides");
        while (draws.get(layout).path("for").asText().startsWith("outline.")) {
            layout++;
        }
        // A maze on squares draws its start first; on rhombille, the lattice's origin as a cave does.
        assertThat(draws.get(layout).path("for").asText()).isEqualTo(generator.equals("maze") && way.equals("squares")
                ? "maze.start" : Map.of("squares", "rooms", "voronoi",
                "voronoi.site[0].x", "penrose", "penrose.offset[0]", "hexagons", "hexagons.origin.x", "rhombille",
                "rhombille.origin.x").get(way));
        assertThat(draws.get(draws.size() - 1).path("for").asText()).isEqualTo("mouse.intelligence");
        assertThat(draws.get(0).has("dist")).isTrue();
        assertThat(first.path("changes").toString()).as("the placeholder is in it").contains("placeholder");
        assertThat(entries.get(1).path("kind").asText()).as("the warm-up follows, with no second snapshot")
                .isNotEqualTo("snapshot");
    }

    @Test
    void goingBackCatchesTheFirstAreaUp() throws Exception {
        setUp();
        crossFirst();
        String pair = ((Stairs) entity(STAIRS)).to();
        traverse(HERO, pair);
        // The mouse is idle with the hero, so it is up next; its wait lets the traverse end.
        String below = store.areaOf(pair).orElseThrow();
        String mouse = mouseIn(below);
        mouseWaits(mouse);
        // Back up, the area waits for the orbiter, idle since the hero left; its wait brings the hero in.
        assertThat(store.exists(HERO)).as("the hero is still on its way").isFalse();
        var response = postIntent(waitIntent(WorldIds.ORBITER, 1.0), ORBITAL);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);

        assertThat(store.areaOf(HERO)).contains(WorldIds.AREA);
        assertThat(area().time()).isEqualTo(2.0);
        assertThat(entity(HERO).position()).as("it arrives at the stairs it left by").isEqualTo(entity(STAIRS).position());
        assertThat(entity(HERO).actionInProgress()).as("it arrives idle").isNull();

        // The level below has only its mouse now: it stands still and gives no turns.
        Area left = (Area) resource(below);
        assertThat(left.activeEntity()).isNull();
        var refused = postIntent(waitIntent(mouse, 1.0), TestSupport.serviceToken("microbe"));
        assertThat(refused.statusCode()).as(refused.body()).isEqualTo(409);
        assertThat(((Area) resource(below)).time()).isEqualTo(left.time());
    }

    @Test
    void theTravellersVersionContinuesAcrossEveryCrossing() throws Exception {
        setUp();
        traverse(HERO, STAIRS);
        long beforeDeparture = entity(HERO).version();
        var response = postIntent(waitIntent(WorldIds.ORBITER, 1.0), ORBITAL);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        String below = store.areaOf(((Stairs) entity(STAIRS)).to()).orElseThrow();
        mouseWaits(mouseIn(below));

        long arrived = entity(HERO).version();
        assertThat(arrived).as("first version in the new area: the last one it had, plus one")
                .isEqualTo(beforeDeparture + 1);

        String pair = ((Stairs) entity(STAIRS)).to();
        traverse(HERO, pair);
        long beforeReturn = entity(HERO).version();
        assertThat(beforeReturn).isGreaterThan(arrived);
        mouseWaits(mouseIn(below));
        response = postIntent(waitIntent(WorldIds.ORBITER, 1.0), ORBITAL);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);

        assertThat(store.areaOf(HERO)).contains(WorldIds.AREA);
        assertThat(entity(HERO).version()).isEqualTo(beforeReturn + 1);
    }

    @Test
    void theNewLevelIsPublishedAsAReloadThatItsNextBatchChainsFrom() throws Exception {
        setUp();
        ConcurrentLinkedQueue<TurnNotice> notices =
                new ConcurrentLinkedQueue<>();
        subscriber.addTurnListener(notices::add);
        traverse(HERO, STAIRS);
        var response = postIntent(waitIntent(WorldIds.ORBITER, 1.0), ORBITAL);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        String below = store.areaOf(((Stairs) entity(STAIRS)).to()).orElseThrow();
        // The level's batches come on its own channel (#378), which nobody could LISTEN on before the level was
        // made: its reload is seen by the notice every subscriber gets, and the chain by the level's log head.
        long deadline = System.currentTimeMillis() + 10_000;
        while (notices.stream().noneMatch(n -> n.area().equals(below)) && System.currentTimeMillis() < deadline) {
            Thread.sleep(20);
        }
        assertThat(notices).filteredOn(n -> n.area().equals(below)).as("the reload's notice")
                .singleElement().satisfies(n -> assertThat(n.mustRead()).isTrue());
        long reloadSeq = jdbc.queryForObject("SELECT last_seq FROM area_log_head WHERE area_id = ?", Long.class,
                below);
        subscriber.listen(below).get(10, TimeUnit.SECONDS);
        mouseWaits(mouseIn(below));

        List<ChangeBatch> ofBelow = new ArrayList<>();
        deadline = System.currentTimeMillis() + 10_000;
        while (ofBelow.isEmpty() && System.currentTimeMillis() < deadline) {
            BATCHES.stream().filter(b -> b.area().equals(below)).forEach(ofBelow::add);
            Thread.sleep(20);
        }

        assertThat(ofBelow).as("the mouse's wait").hasSize(1);
        assertThat(ofBelow.getFirst().reloading()).isFalse();
        assertThat(ofBelow.getFirst().fromLogSeq()).isEqualTo(reloadSeq);
    }
}
