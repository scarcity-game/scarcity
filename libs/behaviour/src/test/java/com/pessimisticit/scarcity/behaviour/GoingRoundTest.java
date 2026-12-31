package com.pessimisticit.scarcity.behaviour;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Mobs go round the one that fights to a free side of their foe, and else wait their turn (#1778). */
class GoingRoundTest {

    private static final int ROUNDS = 30;
    private static final int STILL = 15;
    private static final Position MIDDLE = new Position(6.0, 6.0);

    /** How a mob goes for its foe: as a beast does, or weighing what it can do, as a fighter. */
    enum Way {
        CHASE(can -> new Intelligence(can.strike(), can.chase(), can.pause())),
        FIGHT(can -> new Intelligence(can.withdraw(), can.fight(), can.pause()));

        private final Function<Behaviours, Intelligence> intelligence;

        Way(Function<Behaviours, Intelligence> intelligence) {
            this.intelligence = intelligence;
        }

        Intelligence intelligence() {
            return intelligence.apply(new TestBehaviours("behaviours.step.max-distance=2",
                    "behaviours.pause.duration=1", "behaviours.withdraw.patience=15", "behaviours.search.max-age=60",
                    "controller.principal=test", "controller.weights.strike=1", "controller.weights.step=1",
                    "controller.weights.wait=1").drawing(new SplittableRandom(1)));
        }
    }

    private static Arena open() {
        return new Arena(12, 12, (column, row) -> false).hero(MIDDLE);
    }

    /** {@code count} goblins in file behind one another, coming from the left. */
    private static Arena queue(Arena arena, int count) {
        for (int i = 0; i < count; i++) {
            arena.mob("goblin", new Position(5.0 - 0.55 * i, 6.0));
        }
        return arena;
    }

    @ParameterizedTest
    @EnumSource(Way.class)
    void thoseBehindGoRoundAndAllStrike(Way way) {
        for (int count = 4; count <= 6; count++) {
            Arena arena = queue(open(), count).play(way.intelligence(), ROUNDS);
            assertThat(arena.inReach()).as("of " + count).isEqualTo(count);
            assertThat(arena.moved(STILL)).isZero();
        }
    }

    @ParameterizedTest
    @EnumSource(Way.class)
    void fromAnywhereTheyFindASideEach(Way way) {
        SplittableRandom where = new SplittableRandom(7);
        for (int room = 0; room < 40; room++) {
            Arena arena = open();
            List<Position> taken = new ArrayList<>(List.of(MIDDLE));
            while (taken.size() <= 5) {
                Position at = new Position(where.nextDouble(1.0, 11.0), where.nextDouble(1.0, 11.0));
                if (taken.stream().allMatch(other -> other.distanceTo(at) > 0.7)) {
                    taken.add(at);
                    arena.mob("goblin", at);
                }
            }
            arena.play(way.intelligence(), ROUNDS);
            assertThat(arena.inReach()).as("room " + room).isEqualTo(5);
            assertThat(arena.moved(STILL)).as("room " + room).isZero();
        }
    }

    @ParameterizedTest
    @EnumSource(Way.class)
    void withEveryPlaceTakenTheRestWaitNearAndStandStill(Way way) {
        Arena arena = queue(open(), 9).play(way.intelligence(), 2 * ROUNDS);
        assertThat(arena.inReach()).isGreaterThanOrEqualTo(6);
        assertThat(arena.moved(STILL)).isZero();
        for (String id : arena.mobs()) {
            assertThat(arena.entity(id).position().distanceTo(MIDDLE)).isLessThan(2.5);
            assertThat(arena.mind(id).mode()).isNotEqualTo(Mind.Mode.FLEE);
        }
    }

    @ParameterizedTest
    @EnumSource(Way.class)
    void atAPassagesMouthTheyQueueThoughThereIsALongWayRound(Way way) {
        // A passage one metre wide from x 4 to x 8, open at both ends: the way to its far end is round its walls.
        Arena arena = new Arena(12, 12, (column, row) -> column >= 4 && column < 8 && row >= 2 && row < 10 && row != 6)
                .hero(new Position(5.0, 6.5));
        for (int i = 0; i < 4; i++) {
            arena.mob("goblin", new Position(3.4 - 0.6 * i, 6.5));
        }
        arena.play(way.intelligence(), ROUNDS);
        assertThat(arena.inReach()).isGreaterThanOrEqualTo(1);
        assertThat(arena.moved(STILL)).isZero();
        assertThat(arena.mobs()).allSatisfy(id -> assertThat(arena.track(id))
                .allSatisfy(at -> assertThat(at.x()).isLessThan(5.0).isGreaterThan(0.5))
                .allSatisfy(at -> assertThat(at.y()).isBetween(5.0, 8.0)));
    }

    @ParameterizedTest
    @EnumSource(Way.class)
    void aBigOneFindsRoomAmongSmallOnes(Way way) {
        Arena arena = queue(open(), 3).mob("ogre", new Position(2.0, 6.0)).play(way.intelligence(), ROUNDS);
        assertThat(arena.inReach()).isEqualTo(4);
        assertThat(arena.moved(STILL)).isZero();
    }

    @Test
    void withAWallAtTheFoesSideTheyTakeTheSidesLeft() {
        Arena arena = queue(new Arena(12, 12, (column, row) -> row >= 7).hero(new Position(6.0, 6.6)), 0);
        for (int i = 0; i < 4; i++) {
            arena.mob("goblin", new Position(4.8 - 0.55 * i, 6.6));
        }
        arena.play(Way.CHASE.intelligence(), ROUNDS);
        assertThat(arena.inReach()).isEqualTo(4);
        assertThat(arena.moved(STILL)).isZero();
    }
}
