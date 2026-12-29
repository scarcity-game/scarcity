package com.pessimisticit.scarcity.world.engine;

import static com.pessimisticit.scarcity.world.engine.Room.RAT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Rest;
import com.pessimisticit.scarcity.world.model.rules.Yell;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/** A {@code rest}, and what ends it early. A wall from (5, 2) up hides the west of the room from the hero. */
class RestTest {

    private static final String HERO = "entity:00000000-0000-4000-8000-000000000001";
    private static final String WALL = "entity:00000000-0000-4000-8000-0000000000d2";
    private static final Controller USER = new Controller.User("11111111-1111-4111-8111-111111111111");
    private static final Controller BRAWLER = new Controller.Service("brawler");

    private record Brawler(Function<Turn, ActionSpec> choice) implements Decider {

        @Override
        public boolean decides(Controller controller) {
            return BRAWLER.equals(controller);
        }

        @Override
        public Optional<Decision> decide(AreaView areaView, Turn turn) {
            return Optional.of(new Decision(choice.apply(turn), null));
        }
    }

    private static Entity hero() {
        return new Player("human", "hero").withPosition(new Position(8.0, 6.0)).withMass(70_000.0).withRadius(0.3)
                .withSpeed(1.0).withVision(10.0).withDamageable(true).withHp(10.0).withMaxHp(10.0)
                .withAttributes(new Attributes(1.0, 2.0, 2.0, 2.0)).withActions(List.of("step", "rest"))
                .withController(USER);
    }

    private static Entity rat(double x, double y) {
        return Room.rat(null).withPosition(new Position(x, y)).withRadius(0.1).withDamageable(true).withHp(3.0)
                .withController(BRAWLER).withActions(List.of("step", "wait", "yell"));
    }

    private static Store room(Entity hero, Entity rat) {
        return new Store(Room.area(10.0)).put(HERO, hero).put(WALL, Room.wall(5.0, 2.0, 5.5, 8.0)).put(RAT, rat);
    }

    private static AdvanceResult rest(Store store, double seconds, Boolean untilWhole,
            Function<Turn, ActionSpec> rat) {
        ActionSpec rest = Rest.INSTANCE.spec(new Rest.Params(seconds, untilWhole));
        return store.advance(Intent.of(HERO, rest, USER), new ScriptedRandom(), new Brawler(rat));
    }

    @Test
    void itLastsAsLongAsItSaysWithAMobInSightAllAlong() {
        AdvanceResult result = rest(room(hero(), rat(8.0, 1.0)), 20.0, null, _ -> Room.waitFor(1.0));
        assertThat(result.area().time()).isEqualTo(30.0);
    }

    @Test
    void aMobThatComesIntoSightEndsIt() {
        // Down the hidden side of the wall, then out past its lower end.
        Store store = room(hero(), rat(4.0, 6.0));
        AdvanceResult result = rest(store, 60.0, null, turn -> turn.since() < 14.0 ? Room.stepTo(4.0, 1.0)
                : Room.stepTo(7.0, 1.0));
        double ended = result.area().time();
        assertThat(ended).isGreaterThan(14.0).isLessThan(20.0);
        assertThat(store.state(HERO).idle()).isTrue();
        assertThat(result.log()).filteredOn(ActionInterruptedEntry.class::isInstance)
                .map(ActionInterruptedEntry.class::cast).singleElement().satisfies(entry -> {
                    assertThat(entry.resource()).isEqualTo(HERO);
                    assertThat(entry.result().path("sees").asText()).isEqualTo(RAT);
                });
    }

    @Test
    void aNoiseEndsItAsItSounds() {
        AdvanceResult result = rest(room(hero(), rat(4.0, 6.0)), 60.0, null, turn ->
                turn.since() < 13.0 ? Room.waitFor(1.0) : Yell.specFor());
        assertThat(result.area().time()).isEqualTo(13.0);
    }

    @Test
    void untilWholeItEndsTheMomentItIsAndOneThatIsWholeCannot() {
        Entity hurt = hero().withHp(9.9).asOf(10.0);
        Store store = room(hurt, rat(4.0, 6.0));
        AdvanceResult result = rest(store, 60.0, true, _ -> Room.waitFor(1.0));
        assertThat(result.area().time()).isGreaterThan(10.0).isLessThan(20.0);
        assertThat(store.state(HERO).hp()).isCloseTo(10.0, within(1e-9));
        assertThatThrownBy(() -> rest(room(hero(), rat(4.0, 6.0)), 60.0, true, _ -> Room.waitFor(1.0)))
                .hasMessageContaining("no hp to get back");
    }

    @Test
    void aLongerOneIsRefused() {
        assertThatThrownBy(() -> new Rest.Params(60.1, null)).hasMessageContaining("at most 60");
    }
}
