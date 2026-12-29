package com.pessimisticit.scarcity.world.play;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.resourcemodel.ChangeBatch;
import com.pessimisticit.scarcity.resourcemodel.TurnNotice;
import com.pessimisticit.scarcity.world.MiceOnly;
import com.pessimisticit.scarcity.world.TestSupport;
import com.pessimisticit.scarcity.world.WorldTest;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Placeholder;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.Stash;
import com.pessimisticit.scarcity.world.seed.Levels;
import com.pessimisticit.scarcity.world.seed.WorldIds;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;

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
        tx.executeWithoutResult(_ -> {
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
                .stream()
                .filter(resource -> ((Entity) resource).prototype().equals("mouse"))
                .findFirst()
                .orElseThrow()
                .id();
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
        assertThat(items).as("a mouse").anyMatch(resource -> ((Entity) resource).prototype().equals("mouse"));
        assertThat(items).as("generated walls").filteredOn(resource -> ((Entity) resource).prototype().equals("wall"))
                .hasSizeGreaterThan(4);
        assertThat(store.children(below, ResourceKind.CELL, 0, 50).total())
                .as("the level's cells (#353)").isGreaterThan(4);
    }

    /** Where clients are told that {@code entity} is; null when they aren't. */
    private String where(String entity, String from) throws Exception {
        var response = get(port, "/api/world/where?entity=" + entity + (from == null ? "" : "&from=" + from), token());
        if (response.statusCode() == 404) {
            return null;
        }
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        assertThat(json(response).path("game").asString()).isEqualTo(WorldIds.GAME);
        return json(response).path("area").asString();
    }

    @Test
    void whereTheTravellerIsIsKnownOnItsWayAndOnceItIsThere() throws Exception {
        setUp();
        assertThat(where(HERO, null)).isEqualTo(WorldIds.AREA);
        traverse(HERO, STAIRS);
        acts(waitIntent(WorldIds.ORBITER, 1.0), ORBITAL);
        String below = store.areaOf(((Stairs) entity(STAIRS)).to()).orElseThrow();
        assertThat(store.exists(HERO)).as("the hero is still on its way").isFalse();
        assertThat(where(HERO, WorldIds.AREA)).isEqualTo(below);
        assertThat(where(HERO, null)).as("nothing shows it").isNull();
        mouseWaits(mouseIn(below));
        assertThat(where(HERO, WorldIds.AREA)).isEqualTo(below);
        assertThat(where(HERO, null)).isEqualTo(below);
        assertThat(where("entity:00000000-0000-4000-8000-0000000000ff", WorldIds.AREA)).isNull();
        assertThat(where(below, null)).as("no entity").isNull();
        assertThat(get(port, "/api/world/where", token()).statusCode()).isEqualTo(400);
        assertThat(get(port, "/api/world/where?entity=" + HERO, null).statusCode()).isEqualTo(401);
    }

    @Test
    void whereAMobIsThatWasSeenTakingTheStairsIsKnownFromItsDepartureOnly() throws Exception {
        setUp();
        crossFirst();
        String goblin = "entity:00000000-0000-4000-8000-0000000000d2";
        tx.executeWithoutResult(_ -> store.create(Prototypes.standard().get("goblin")
                .withPosition(new Position(3.0, 2.0)).withId(goblin), WorldIds.AREA));
        String pair = ((Stairs) entity(STAIRS)).to();
        String below = store.areaOf(pair).orElseThrow();
        traverse(HERO, pair);
        mouseWaits(mouseIn(below));
        String takes = "{\"entity\":\"" + goblin + "\",\"actionSpec\":{\"type\":\"traverse\",\"params\":{\"stairs\":\""
                + STAIRS + "\"}}}";
        for (int turn = 0; turn < 20 && store.areaOf(goblin).equals(Optional.of(WorldIds.AREA)); turn++) {
            String up = area().activeEntity().entity();
            if (up.equals(goblin)) {
                acts(store.exists(HERO) ? takes : waitIntent(goblin, 1.0), TestSupport.serviceToken("brawler"));
            } else {
                acts(waitIntent(up, 1.0), up.equals(HERO) ? token() : ORBITAL);
            }
        }
        assertThat(store.areaOf(HERO)).contains(WorldIds.AREA);
        assertThat(where(goblin, WorldIds.AREA)).as("the hero saw where it went").isEqualTo(below);
        assertThat(where(goblin, null)).as("but doesn't see it there").isNull();
    }

    @Test
    void aNewDepthIsANotableEventOfItsGameOnce() throws Exception {
        setUp();
        String path = "/api/world/games/" + WorldIds.GAME + "/aggregates";
        JsonNode before = json(get(port, path, TestSupport.validToken()));
        assertThat(before.path("events").isEmpty()).isTrue();
        crossFirst();

        JsonNode after = json(get(port, path, TestSupport.validToken()));
        assertThat(after.path("totals").path("areasGenerated").asDouble()).isEqualTo(
                before.path("totals").path("areasGenerated").asDouble() + 1);
        assertThat(after.path("events").size()).isEqualTo(1);
        JsonNode event = after.path("events").path(0);
        assertThat(event.path("kind").asString()).isEqualTo("depth");
        assertThat(event.path("body").path("depth").asInt()).isEqualTo(1);
        assertThat(event.path("time").asDouble()).isPositive();
        assertThat(event.path("wallTime").asString()).isNotEmpty();
        JsonNode listed = json(get(port, "/api/world/games/totals?game=" + WorldIds.GAME + "&game=game:none",
                TestSupport.validToken()));
        assertThat(listed.path("items").findValuesAsString("game")).containsExactly(WorldIds.GAME);
        assertThat(get(port, "/api/world/games/game:none/aggregates", TestSupport.validToken()).statusCode())
                .isEqualTo(404);
    }

    @Test
    void theOtherStairsDownLeadToTheSameLevelAndBackToThemselves() throws Exception {
        setUp();
        String other = "entity:00000000-0000-4000-8000-0000000000d3";
        tx.executeWithoutResult(_ -> store.create(Stairs.down("stairs").withPosition(new Position(5.0, 5.0))
                .withId(other), WorldIds.AREA));
        crossFirst();

        Stairs taken = (Stairs) entity(STAIRS);
        Stairs beside = (Stairs) entity(other);
        assertThat(beside.toArea()).isEqualTo(taken.toArea());
        Stairs pair = (Stairs) entity(beside.to());
        assertThat(pair.to()).isEqualTo(other);
        assertThat(pair.leadsTo()).isEqualTo(area().name());
        assertThat(pair.position()).isNotEqualTo(entity(taken.to()).position());
        assertThat(entity(HERO).position()).isEqualTo(entity(taken.to()).position());
    }

    @Test
    void theEntranceOfAWingLeadsIntoItsBranchAndTheStairsThereFurtherDownIt() throws Exception {
        setUp();
        String entrance = "entity:00000000-0000-4000-8000-0000000000d4";
        tx.executeWithoutResult(_ -> {
            Stairs besideIt = (Stairs) entity(STAIRS);
            store.update(besideIt.into(MiceOnly.WING, "Burrow 1"));
            store.create(Stairs.down("stairs").withLeadsTo("Mice 1").withPosition(new Position(5.0, 5.0))
                    .withId(entrance), WorldIds.AREA);
        });
        crossFirst();

        Area wing = (Area) resource(store.areaOf(HERO).orElseThrow());
        assertThat(wing.branch()).isEqualTo(MiceOnly.WING);
        assertThat(wing.name()).isEqualTo("Burrow 1");
        assertThat(((Stairs) entity(entrance)).unmade()).as("the way on down the main dungeon").isTrue();
        assertThat(store.children(wing.id(), ResourceKind.ENTITY, 0, 50).items())
                .filteredOn(resource -> resource instanceof Stairs stairs && stairs.leadsDown())
                .singleElement().satisfies(down -> {
                    assertThat(((Stairs) down).leadsTo()).isEqualTo("Burrow 2");
                    assertThat(((Stairs) down).branch()).isNull();
                });
    }

    private void acts(String body, String token) throws Exception {
        var response = postIntent(body, token);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    }

    @Test
    void aMobThatFollowsArrivesAsFarBehindAsItWas() throws Exception {
        setUp();
        String goblin = "entity:00000000-0000-4000-8000-0000000000d2";
        String brawler = TestSupport.serviceToken("brawler");
        tx.executeWithoutResult(_ -> store.create(Prototypes.standard().get("goblin")
                .withPosition(new Position(3.0, 2.0))
                .withId(goblin), WorldIds.AREA));
        traverse(HERO, STAIRS);
        acts(waitIntent(WorldIds.ORBITER, 5.0), ORBITAL);
        acts(waitIntent(goblin, 1.0), brawler);
        String below = store.areaOf(((Stairs) entity(STAIRS)).to()).orElseThrow();
        acts("{\"entity\":\"" + goblin + "\",\"actionSpec\":{\"type\":\"traverse\",\"params\":{\"stairs\":\"" + STAIRS
                + "\"}}}", brawler);
        assertThat(area().time()).as("the area above ran on to the orbiter's turn").isEqualTo(5.0);

        mouseWaits(mouseIn(below));
        assertThat(store.areaOf(HERO)).as("the hero left at 1").contains(below);
        assertThat(((Area) resource(below)).time()).isEqualTo(1.0);
        assertThat(store.exists(goblin)).as("the goblin left at 2").isFalse();

        acts(waitIntent(HERO, 3.0), token());
        mouseWaits(mouseIn(below));
        assertThat(store.areaOf(goblin)).as("so it arrives at 2").contains(below);
        assertThat(((Area) resource(below)).time()).isEqualTo(2.0);
        assertThat(entity(goblin).position()).as("beside the hero, who stands on the stairs")
                .isNotEqualTo(entity(HERO).position());
        assertThat(((Area) resource(below)).passage()).as("the level knows how wide its ways are").isNotNull();
    }

    @Test
    void comingBackToAnAreaThatIsAheadArrivesAtItsTime() throws Exception {
        setUp();
        traverse(HERO, STAIRS);
        acts(waitIntent(WorldIds.ORBITER, 5.0), ORBITAL);
        assertThat(area().time()).as("the hero left at 1 and the area went on").isEqualTo(5.0);
        String pair = ((Stairs) entity(STAIRS)).to();
        String below = store.areaOf(pair).orElseThrow();
        mouseWaits(mouseIn(below));
        traverse(HERO, pair);
        mouseWaits(mouseIn(below));
        acts(waitIntent(WorldIds.ORBITER, 1.0), ORBITAL);

        assertThat(store.areaOf(HERO)).contains(WorldIds.AREA);
        assertThat(area().time()).as("not back at 2, when it left the level below").isGreaterThan(5.0).isLessThan(5.1);
        assertThat(((Stairs) entity(STAIRS)).taken()).as("it is back: no trail").isNull();
    }

    @Test
    void whatTheTravellerCarriesCrossesWithIt() throws Exception {
        setUp();
        String dagger = "item:00000000-0000-4000-8000-0000000000d1";
        tx.executeWithoutResult(_ -> store.create(ItemPrototypes.standard().get("dagger").withEquipped(true)
                .withId(dagger), HERO));
        crossFirst();

        assertThat(store.areaOf(HERO).orElseThrow()).isNotEqualTo(WorldIds.AREA);
        assertThat(resource(HERO).children()).containsExactly(dagger);
        assertThat(((Item) resource(dagger)).equipped()).isTrue();
    }

    @Test
    void theTravellerPicksUpWhatLiesOnTheMadeLevel() throws Exception {
        setUp();
        crossFirst();
        String below = store.areaOf(HERO).orElseThrow();
        Stash find = (Stash) children(below).stream().filter(Stash.class::isInstance).findFirst().orElseThrow();
        Item pebbles = (Item) resource(find.children().getFirst());
        tx.executeWithoutResult(_ -> store.update(entity(HERO).withPosition(find.position())
                .withActions(List.of("wait", "pick-up"))));

        acts("{\"entity\":\"" + HERO + "\",\"actionSpec\":{\"type\":\"pick-up\",\"params\":{\"item\":\"" + pebbles.id()
                + "\"}}}", token());
        mouseWaits(mouseIn(below));

        assertThat(resource(HERO).children()).singleElement().satisfies(id -> {
            Item held = (Item) resource(id);
            assertThat(held.prototype()).isEqualTo("pebble");
            assertThat(held.count()).isEqualTo(pebbles.count());
            assertThat(held.mass()).isEqualTo(pebbles.mass());
        });
        assertThat(store.exists(find.id())).as("an empty stash goes away").isFalse();
    }

    static List<String> strategies() {
        return Levels.STRATEGIES;
    }

    @ParameterizedTest
    @MethodSource("strategies")
    void theMadeLevelsLogBeginsWithHowItWasMade(String strategy) throws Exception {
        setUp();
        Levels.Level level = chosenLevels.choose(strategy, 1);
        crossFirst();

        String below = store.areaOf(HERO).orElseThrow();
        var response = get(port, "/api/world/log?area=" + below + "&limit=2", ORBITAL);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        var entries = json(response).path("entries");
        var first = entries.get(0);
        assertThat(first.path("seq").asLong()).isEqualTo(1L);
        assertThat(first.path("kind").asText()).isEqualTo("snapshot");
        // How it was made (#312, #387, #395, #422); the draws that made it are not logged (#515).
        JsonNode generation = first.path("generation");
        assertThat(generation.path("tessellation")).isEqualTo(JSON.valueToTree(level.tessellation()));
        assertThat(generation.path("generator")).isEqualTo(JSON.valueToTree(level.generator()));
        assertThat(generation.path("outline")).isEqualTo(JSON.valueToTree(level.outline()));
        assertThat(first.path("draws").isEmpty()).as("no generation draw is logged").isTrue();
        String stored = jdbc.queryForObject(
                "SELECT body::text FROM area_log WHERE area_id = ? AND seq = 1", String.class, below);
        assertThat(stored).as("the placeholder is in it").contains("placeholder");
        assertThat(first.path("changes").toString())
                .as("but the hero hadn't seen anything yet, itself on its way included")
                .doesNotContain("placeholder").doesNotContain("cell:");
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
        assertThat(entity(HERO).position())
                .as("it arrives at the stairs it left by")
                .isEqualTo(entity(STAIRS).position());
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
        while (notices.stream().noneMatch(notice -> notice.area().equals(below))
                && System.currentTimeMillis() < deadline) {
            Thread.sleep(20);
        }
        assertThat(notices).filteredOn(notice -> notice.area().equals(below)).as("the reload's notice")
                .singleElement().satisfies(notice -> assertThat(notice.mustRead()).isTrue());
        long reloadSeq = jdbc.queryForObject("SELECT last_seq FROM area_log_head WHERE area_id = ?", Long.class,
                below);
        subscriber.listen(below).get(10, TimeUnit.SECONDS);
        mouseWaits(mouseIn(below));

        List<ChangeBatch> ofBelow = new ArrayList<>();
        deadline = System.currentTimeMillis() + 10_000;
        while (ofBelow.isEmpty() && System.currentTimeMillis() < deadline) {
            BATCHES.stream().filter(batch -> batch.area().equals(below)).forEach(ofBelow::add);
            Thread.sleep(20);
        }

        assertThat(ofBelow).as("the mouse's wait, in parts: all that the hero sees as it arrives").isNotEmpty();
        assertThat(ofBelow).allSatisfy(batch -> {
            assertThat(batch.reloading()).isFalse();
            assertThat(batch.fromLogSeq()).isEqualTo(reloadSeq);
        });
    }
}
