package com.pessimisticit.scarcity.world.engine;

import static com.pessimisticit.scarcity.world.engine.Room.RAT;
import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Compass;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Heard;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Span;
import com.pessimisticit.scarcity.world.model.TimedEffect;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Sleep;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * What a player is shown (docs/resources.md, "What a player sees"): the hero is west of a wall that leaves a gap at the
 * north end, the rat east of it.
 */
class FogTest {

    private static final String HERO = "entity:00000000-0000-4000-8000-000000000001";
    private static final String DIVIDER = "entity:00000000-0000-4000-8000-0000000000e2";
    private static final Controller USER = new Controller.User("00000000-0000-4000-8000-0000000000aa");
    private static final Controller BRAWLER = new Controller.Service("brawler");
    private static final Position HOME = new Position(3.0, 3.0);
    private static final Position BY_THE_GAP = new Position(4.0, 7.0);

    /** The rat's turns, decided by {@code choice}. */
    private record Rat(Function<Entity, ActionSpec> choice) implements Decider {
        @Override
        public boolean decides(Controller controller) {
            return BRAWLER.equals(controller);
        }

        @Override
        public Optional<Decision> decide(AreaView areaView, Turn turn) {
            return Optional.of(new Decision(choice.apply(areaView.peek(turn.entity())), null));
        }
    }

    private static final Rat STILL = new Rat(_ -> Room.waitFor(1.0));

    private final Store store;
    private SeenArea seen;

    FogTest() {
        this.store = Room.walled(0.0)
                .put(DIVIDER, Room.wall(5.0, -0.5, 5.2, 6.0))
                .put(HERO, hero(3.0, 3.0))
                .put(RAT, Room.rat(null).withController(BRAWLER).withPosition(new Position(8.0, 5.0)));
        this.seen = Fog.fresh(store.snapshot()).seen();
    }

    private static Entity hero(double x, double y) {
        return Room.state("""
                {"resourceKind":"entity","entityKind":"player","prototype":"hero","name":"hero",
                 "position":{"x":%s,"y":%s},
                 "speed":1.0,"mass":70000.0,"radius":0.3,"actions":["step","wait"],
                 "controller":{"kind":"user","sub":"%s"}}"""
                .formatted(x, y, "00000000-0000-4000-8000-0000000000aa"));
    }

    private SeenAdvance act(ActionSpec action, Decider rat) {
        AreaSnapshot snapshot = store.snapshot();
        SeenArea before = seen;
        AdvanceResult result = store.advance(Intent.of(HERO, action, USER), new ScriptedRandom(), rat);
        SeenAdvance advance = Fog.over(snapshot, before).follow(result);
        seen = advance.after();
        assertThat(replayed(before, advance.log()))
                .as("the log leads from one view to the next")
                .isEqualTo(states(seen));
        assertThat(seen.things().get(HERO).resource().version()).as("the version an intent names")
                .isEqualTo(store.version(HERO));
        return advance;
    }

    private SeenAdvance stepTo(Position to) {
        return act(Room.stepTo(to.x(), to.y()), STILL);
    }

    private static Map<String, JsonNode> states(SeenArea area) {
        Map<String, JsonNode> states = new HashMap<>();
        area.snapshotChanges().forEach(change -> states.put(change.path("id").asString(), change.path("state")));
        states.remove(Room.AREA);
        return states;
    }

    /** What a client that applies each entry's changes, as it does those of any log, holds at the end. */
    private static Map<String, JsonNode> replayed(SeenArea before, List<SeenEntry> log) {
        Map<String, JsonNode> held = states(before);
        log.forEach(entry -> entry.body().path("changes").forEach(change -> {
            String id = change.path("id").asString();
            if (change.path("op").asString().equals("destroyed")) {
                held.remove(id);
            } else {
                assertThat(held.containsKey(id)).as(change.path("op").asString() + " " + id)
                        .isEqualTo(change.path("op").asString().equals("changed"));
                held.put(id, change.path("state"));
            }
        }));
        return held;
    }

    private Entity shown(String id) {
        Seen thing = seen.things().get(id);
        return thing == null ? null : (Entity) thing.resource();
    }

    private static String text(List<SeenEntry> log) {
        return log.toString();
    }

    @Test
    void whatAWallHidesIsNeitherShownNorLogged() {
        assertThat(shown(RAT)).isNull();
        assertThat(seen.things()).containsKeys(HERO, DIVIDER);

        SeenAdvance advance = act(Room.waitFor(3.0), new Rat(_ -> Room.waitFor(0.5)));

        assertThat(store.log().toString()).as("the rat did act").contains(RAT);
        assertThat(text(advance.log())).doesNotContain(RAT);
        assertThat(seen.area().queue()).extracting(Turn::entity).containsOnly(HERO);
    }

    @Test
    void aNoiseFromBehindAWallIsHeardWithoutSayingWhereItWasOrWhoMadeIt() {
        store.put(RAT, Room.orbiter().withController(BRAWLER).withPosition(new Position(6.5, 3.0)));

        SeenAdvance advance = act(Room.waitFor(3.0), new Rat(walker -> walker.position().x() > 6.0
                ? Room.stepTo(5.7, 3.0) : Room.waitFor(1.0)));

        assertThat(store.log().toString()).as("it did sound").contains("noise");
        assertThat(advance.log()).extracting(entry -> entry.body().path("loggedEffect").path("type").asString(""))
                .contains("hear").doesNotContain("noise");
        assertThat(text(advance.log())).doesNotContain(RAT);
    }

    /** Waits, and notes what the rat hears. */
    private static final class Listening implements Decider {
        private final List<Heard> heard = new ArrayList<>();

        @Override
        public boolean decides(Controller controller) {
            return STILL.decides(controller);
        }

        @Override
        public Optional<Decision> decide(AreaView areaView, Turn turn) {
            return STILL.decide(areaView, turn);
        }

        @Override
        public void heard(String id, Heard noise) {
            assertThat(id).isEqualTo(RAT);
            heard.add(noise);
        }
    }

    @Test
    void whatAMobInSightHearsIsNotTold() {
        store.put(RAT, store.state(RAT).withPosition(new Position(6.0, 7.0)));
        stepTo(BY_THE_GAP);
        assertThat(shown(RAT).remembered()).isFalse();

        Listening rat = new Listening();
        SeenAdvance advance = act(Room.stepTo(3.5, 7.0), rat);

        assertThat(rat.heard).extracting(Heard::direction).containsExactly(Compass.WEST);
        assertThat(advance.log()).extracting(entry -> entry.body().path("loggedEffect").path("type").asString(""))
                .as("the hero's own noise, and nobody told of it").contains("noise").doesNotContain("hear");
        assertThat(text(advance.log())).doesNotContain("heard");
        assertThat(states(seen).get(RAT).toString()).doesNotContain("heard");
    }

    @Test
    void aSleeperIsShownAsleepInSightAndNothingIsToldOfOneOutOfSight() {
        store.put(RAT, store.state(RAT).withActions(List.of("wait", "sleep")).withPosition(new Position(6.0, 7.0)));
        Rat tired = new Rat(_ -> Sleep.specFor());
        SeenAdvance hidden = act(Room.waitFor(1.0), tired);
        assertThat(store.state(RAT).dormant()).isTrue();
        assertThat(text(hidden.log())).doesNotContain(RAT).doesNotContain("sleep");

        act(Room.stepTo(BY_THE_GAP.x(), BY_THE_GAP.y()), tired);
        assertThat(shown(RAT).dormant()).as("sight doesn't wake it").isTrue();

        // It hears the hero go: awake in sight, and what it does once out of sight is not told.
        act(Room.stepTo(HOME.x(), HOME.y()), STILL);
        assertThat(store.state(RAT).dormant()).isFalse();
        assertThat(shown(RAT).remembered()).isTrue();
        assertThat(shown(RAT).dormant()).as("it was seen waking").isFalse();
    }

    @Test
    void whatGoesOutOfSightStaysWhereItWasLastSeenWhateverItDoes() {
        stepTo(BY_THE_GAP);
        assertThat(shown(RAT).remembered()).isFalse();

        stepTo(HOME);
        assertThat(shown(RAT).remembered()).isTrue();
        long version = shown(RAT).version();

        SeenAdvance advance = act(Room.waitFor(2.0), new Rat(rat -> Room.stepTo(8.0, rat.position().y() - 0.5)));

        assertThat(store.state(RAT).position().y()).isLessThan(5.0);
        assertThat(shown(RAT).position()).isEqualTo(new Position(8.0, 5.0));
        assertThat(shown(RAT).version()).as("nothing tells that it changed").isEqualTo(version);
        assertThat(text(advance.log())).doesNotContain(RAT);
    }

    @Test
    void aPlaceSeenAgainShowsWhatIsThereNow() {
        stepTo(BY_THE_GAP);
        stepTo(HOME);
        act(Room.waitFor(6.0), new Rat(rat -> rat.position().x() > 5.8 ? Room.stepTo(5.7, 1.0) : Room.waitFor(1.0)));

        stepTo(BY_THE_GAP);
        assertThat(store.state(RAT).position().x()).as("it hides behind the wall").isLessThan(5.8);
        assertThat(shown(RAT)).as("not where it was, and not in sight").isNull();
    }

    @Test
    void whatIsSeenGoingIsNotRemembered() {
        stepTo(BY_THE_GAP);
        SeenAdvance advance = act(Room.waitFor(6.0), new Rat(rat -> rat.position().x() > 5.8
                ? Room.stepTo(5.7, 1.0) : Room.waitFor(1.0)));

        assertThat(text(advance.log())).as("its step was seen").contains(RAT);
        assertThat(shown(RAT)).as("the place it was last seen at is in sight, and empty").isNull();
    }

    @Test
    void onceTheCharacterHasLeftAllIsRemembered() {
        stepTo(BY_THE_GAP);
        Store without = Room.walled(store.area().time());
        SeenArea left = Fog.over(without.snapshot(), new SeenArea(seen.area(), seen.things())).seen();

        assertThat(left.things()).doesNotContainKey(HERO).containsKey(Room.EAST_WALL);
        assertThat(left.things().get(Room.EAST_WALL).resource().remembered()).isTrue();
    }

    private static Cell wallCell(String id, double x, double y) {
        List<Position> outline = List.of(new Position(x, y), new Position(x + 0.5, y), new Position(x + 0.5, y + 0.5),
                new Position(x, y + 0.5));
        return Cell.of(id, Cell.Kind.WALL, outline, Collections.nCopies(4, new Cell.Neighbour(null, null)), null)
                .withVersion(1);
    }

    @Test
    void aWallInRangeButBehindAnotherIsNotShownNorIsItsCell() {
        String near = "cell:00000000-0000-4000-8000-0000000000f1";
        String hidden = "cell:00000000-0000-4000-8000-0000000000f2";
        String hiddenWall = "entity:00000000-0000-4000-8000-0000000000f3";
        AreaSnapshot room = store.put(hiddenWall, Room.wall(7.0, 2.75, 7.5, 3.25)).snapshot();
        AreaSnapshot withCells = new AreaSnapshot(room.area(), room.entities(), room.items(), room.roots(),
                new TreeMap<>(Map.of(near, wallCell(near, 4.0, 2.75), hidden, wallCell(hidden, 7.0, 2.75))));

        assertThat(Fog.fresh(withCells).seen().things()).containsKeys(near, DIVIDER)
                .doesNotContainKeys(hidden, hiddenWall);
    }

    @Test
    void asAnAreaItHoldsWhatWasSeenAndNothingElse() {
        assertThat(seen.areaView().entities()).containsKeys(HERO, DIVIDER).doesNotContainKey(RAT);
        assertThat(seen.areaView().area()).isEqualTo(seen.area());
    }

    @Test
    void asAnAreaItLeavesOutAWallWhoseCellIsNotSeen() {
        String wall = "entity:00000000-0000-4000-8000-0000000000e9";
        Entity shapeless = WorldJson.MODEL.fromJson("""
                {"resourceKind":"entity","entityKind":"fixed","prototype":"wall","name":"granite wall","overlap":false,
                 "position":{"x":1.0,"y":1.0},"cell":"cell:00000000-0000-4000-8000-000000000099"}""", Entity.class)
                .withId(wall);
        Map<String, Seen> things = new HashMap<>(seen.things());
        things.put(wall, new Seen(shapeless, seen.area().id()));
        assertThat(new SeenArea(seen.area(), things).areaView().entities()).doesNotContainKey(wall).containsKey(HERO);
    }

    @Test
    void eyesThatSeeFartherForAWhileShowWhatIsFartherAndThenNoLonger() {
        Entity eagle = ((Creature) hero(3.0, 7.0).withVision(4.0))
                .withEffect(new TimedEffect("eagle-eyes", null, Map.of(Capacity.VISION, 1.5), null, Span.of(2.0)), 0.0);
        store.put(HERO, eagle).put(RAT, Room.rat(null).withController(BRAWLER).withPosition(new Position(8.0, 7.0)));
        seen = Fog.fresh(store.snapshot()).seen();
        assertThat(seen.things().get(RAT).remembered()).as("5 m away, within 1.5 x 4").isFalse();

        act(Room.waitFor(1.0), STILL);
        assertThat(seen.things().get(RAT).remembered()).isFalse();
        act(Room.waitFor(2.0), STILL);
        assertThat(seen.things().get(RAT).remembered()).as("out of sight again").isTrue();
    }
}
