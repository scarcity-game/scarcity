package com.pessimisticit.scarcity.behaviour;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.TurnFrame;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Compass;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Heard;
import com.pessimisticit.scarcity.world.model.LastSeen;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Noise;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Where a hunter at the origin with nobody in sight goes, its turn since 100. */
class RoamingTest {

    private static final String AREA = "area:00000000-0000-4000-8000-000000000002";
    private static final String SELF = "entity:00000000-0000-4000-8000-000000000021";
    private static final String FOE = "entity:00000000-0000-4000-8000-000000000022";
    private static final String WALL = "entity:00000000-0000-4000-8000-000000000023";
    private static final Position ORIGIN = new Position(0.0, 0.0);
    private static final double NOW = 100.0;

    private static Situation turn(Memory memory, Map<String, Entity> walls) {
        Entity self = Prototypes.standard().get("goblin").withPosition(ORIGIN).withId(SELF).withVersion(1);
        Map<String, Entity> entities = new HashMap<>(walls);
        entities.put(SELF, self);
        return new Situation(new TurnFrame(AREA, SELF, 1, NOW), self, AreaView.of(AREA, new Area(AREA, NOW), entities),
                Factions.NONE, memory);
    }

    private static Position goes(Memory memory, Map<String, Entity> walls) {
        Behaviours can = new TestBehaviours("behaviours.step.max-distance=1", "behaviours.search.max-age=60",
                "behaviours.listen.max-age=20", "controller.principal=test", "controller.weights.step=1")
                .drawing(new SplittableRandom(7));
        return WorldJson.MODEL.fromJson(new Intelligence(can.search(), can.listen(), can.roam())
                .options(turn(memory, walls)).getFirst().actionSpec().params(), Step.Params.class).to();
    }

    private static Heard noise(double loudness, Compass direction, double time) {
        return new Heard(Noise.Kind.FIGHT, loudness, direction, time);
    }

    private static Memory heard(Heard... noises) {
        return new Memory(List.of(), List.of(noises), null, null);
    }

    @ParameterizedTest
    @EnumSource(Compass.class)
    void itGoesTheWayANoiseCameFrom(Compass direction) {
        Position to = goes(heard(noise(2.0, direction, 90.0)), Map.of());
        assertThat(ORIGIN.compassTo(to)).isEqualTo(direction);
        assertThat(to.distanceTo(ORIGIN)).as("a whole step").isCloseTo(1.0, offset(1e-9));
    }

    @Test
    void theLoudestOfLateCountsAndOnlyWithADirection() {
        Position to = goes(heard(noise(2.0, Compass.WEST, 99.0), noise(50.0, null, 98.0),
                noise(5.0, Compass.EAST, 80.0), noise(9.0, Compass.SOUTH, 79.0)), Map.of());
        assertThat(ORIGIN.compassTo(to)).isEqualTo(Compass.EAST);
        Position roamed = goes(Memory.NONE, Map.of());
        assertThat(goes(heard(noise(50.0, null, 98.0), noise(9.0, Compass.SOUTH, 79.0)), Map.of())).isEqualTo(roamed);
    }

    @Test
    void whereItLastSawAFoeBeatsANoiseUnlessThatIsLongAgo() {
        Heard west = noise(50.0, Compass.WEST, 99.0);
        Position north = new Position(0.0, 5.0);
        Memory fresh = new Memory(List.of(new LastSeen(FOE, north, 40.0)), List.of(west), null, null);
        assertThat(ORIGIN.compassTo(goes(fresh, Map.of()))).isEqualTo(Compass.NORTH);
        Memory stale = new Memory(List.of(new LastSeen(FOE, north, 39.0)), List.of(west), null, null);
        assertThat(ORIGIN.compassTo(goes(stale, Map.of()))).isEqualTo(Compass.WEST);
    }

    @Test
    void withNoWayThereItGoesToTheSideOfIt() {
        // A block just north of it, too big to go round to a point inside it.
        Entity block = Materials.standard().get("granite").wall(List.of(new Position(-0.6, 0.3), new Position(5.0, 0.3),
                new Position(5.0, 5.0), new Position(-0.6, 5.0))).withId(WALL).withVersion(1);
        Position to = goes(heard(noise(2.0, Compass.NORTH, 99.0)), Map.of(WALL, block));
        assertThat(ORIGIN.compassTo(to)).as("neither north-west nor north-east is free").isEqualTo(Compass.WEST);
    }
}
