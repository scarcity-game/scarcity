package com.pessimisticit.scarcity.world.engine;

import static com.pessimisticit.scarcity.world.engine.Room.ORBITER;
import static com.pessimisticit.scarcity.world.engine.Room.RAT;
import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Arrive;
import com.pessimisticit.scarcity.world.model.rules.Pursuit;
import com.pessimisticit.scarcity.world.model.rules.Traverse;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;

/**
 * An area runs on after its last player or npc left by stairs only while a mob is after it (docs/actions.md,
 * "Pursuit").
 */
class PursuitTest {

    private static final String STAIRS = "entity:00000000-0000-4000-8000-0000000000a1";
    private static final String PAIR = "entity:00000000-0000-4000-8000-0000000000a2";
    private static final String PAIR_AREA = "area:00000000-0000-4000-8000-0000000000a2";
    private static final String PLACEHOLDER = "entity:00000000-0000-4000-8000-0000000000b1";
    private static final Controller BRAWLER = new Controller.Service("brawler");
    private static final ActionSpec TAKE = new Traverse.Params(STAIRS).spec();

    private record Brawler(BiFunction<AreaView, Turn, ActionSpec> choice) implements Decider {
        @Override
        public boolean decides(Controller controller) {
            return BRAWLER.equals(controller);
        }

        @Override
        public Optional<Decision> decide(AreaView areaView, Turn turn) {
            return Optional.of(new Decision(choice.apply(areaView, turn), null));
        }
    }

    /** The rat, 3 m from the stairs, able to take them. */
    private static Entity rat() {
        return Room.rat(null).withPosition(new Position(5.5, 4.0)).withController(BRAWLER)
                .withActions(List.of("step", "wait", "traverse"));
    }

    private static Store store(Entity rat) {
        return new Store(Room.area(10.0))
                .put(ORBITER, Room.orbiter().withActions(List.of("step", "wait", "traverse")))
                .put(STAIRS, Stairs.down("stairs").withTo(PAIR, PAIR_AREA).withPosition(new Position(8.5, 4.0)))
                .put(RAT, rat);
    }

    /** Waits until the orbiter has gone, then goes to the stairs and takes them. */
    private static ActionSpec follow(AreaView view, Turn turn) {
        Entity self = view.peek(turn.entity());
        if (view.exists(ORBITER)) {
            return Room.waitFor(1.0);
        }
        return self.position().x() < 8.0 ? Room.stepTo(8.0, 4.0) : TAKE;
    }

    @Test
    void aMobAfterTheOneWhoLeftFollowsAsFarBehindAsItWas() {
        Store store = store(rat().withFoe(ORBITER));
        AdvanceResult result = store.advance(Room.intent(TAKE), new ScriptedRandom(), new Brawler(PursuitTest::follow));

        assertThat(result.departures()).extracting(departure -> departure.entity().id()).containsExactly(ORBITER, RAT);
        assertThat(result.departures().get(0).time()).isEqualTo(11.0);
        assertThat(result.departures().get(1).time()).as("2.5 m at 1 m/s, and 1 s on the stairs").isEqualTo(14.5);
        assertThat(result.area().time()).as("it stops when the last pursuer is gone").isEqualTo(14.5);
        assertThat(((Stairs) store.state(STAIRS)).taken().entity()).as("a mob leaves no trail").isEqualTo(ORBITER);
        assertThat(result.area().activeEntity()).isNull();
    }

    @Test
    void anAreaWithNobodyAfterTheOneWhoLeftStopsAtOnce() {
        Store store = store(rat());
        AdvanceResult result = store.advance(Room.intent(TAKE), new ScriptedRandom(), new Brawler(PursuitTest::follow));

        assertThat(result.departures()).hasSize(1);
        assertThat(result.area().time()).isEqualTo(11.0);
    }

    @Test
    void aPursuerThatNeverGetsToTheStairsGivesUp() {
        Store store = store(rat().withFoe(ORBITER));
        AdvanceResult result = store.advance(Room.intent(TAKE), new ScriptedRandom(),
                new Brawler((view, turn) -> Room.waitFor(1.0)));

        assertThat(result.departures()).hasSize(1);
        assertThat(result.area().time()).isEqualTo(11.0 + Pursuit.WINDOW);
        assertThat(result.area().activeEntity()).isNull();
    }

    @Test
    void theTrailEndsWhenTheOneWhoLeftIsBack() {
        Stairs taken = Stairs.down("stairs").withTo(PAIR, PAIR_AREA)
                .withTaken(new Stairs.Taken(ORBITER, null, 1.0));
        Entity placeholder = new Arrive.Params(3.0)
                .placeholder(Room.orbiter().withId(ORBITER), List.of(), new Position(8.5, 4.0));
        Store store = new Store(Room.area(2.0)).put(STAIRS, taken.withPosition(new Position(8.5, 4.0)))
                .put(PLACEHOLDER, placeholder);
        store.warmUp(5.0, new ScriptedRandom());

        assertThat(store.has(ORBITER)).isTrue();
        assertThat(((Stairs) store.state(STAIRS)).taken()).isNull();
    }

    @Test
    void oneThatArrivesWhereSomebodyStandsAppearsBesideThem() {
        Entity standing = Room.rat(Room.repeatWait(1.0)).withRadius(0.4).withPosition(new Position(5.0, 4.0));
        Entity placeholder = new Arrive.Params(3.0)
                .placeholder(Room.orbiter().withRadius(0.3).withId(ORBITER), List.of(), new Position(5.0, 4.0));
        Store store = new Store(Room.area(0.0)).put(RAT, standing).put(PLACEHOLDER, placeholder);
        store.warmUp(3.0, new ScriptedRandom());

        double apart = store.state(ORBITER).position().distanceTo(new Position(5.0, 4.0));
        assertThat(apart).isGreaterThan(0.7).isLessThan(0.8);
    }
}
