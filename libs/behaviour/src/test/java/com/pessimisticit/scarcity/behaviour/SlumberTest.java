package com.pessimisticit.scarcity.behaviour;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.TurnFrame;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Compass;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Heard;
import com.pessimisticit.scarcity.world.model.LastSeen;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Npc;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.UnseenAttack;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Noise;
import com.pessimisticit.scarcity.world.model.rules.Sleep;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** When a mob falls asleep: a goblin, awake since 10, that sleeps after 30 s of quiet. */
class SlumberTest {

    private static final String AREA = "area:00000000-0000-4000-8000-000000000002";
    private static final String SELF = "entity:00000000-0000-4000-8000-000000000021";
    private static final String OTHER = "entity:00000000-0000-4000-8000-000000000022";
    private static final Position HERE = new Position(0.0, 0.0);
    private static final Position THERE = new Position(3.0, 0.0);
    private static final Mind AWAKE = new Mind(Mind.Mode.HUNT, 10.0, null, null).awakeSince(10.0);
    private static final Slumber SLUMBER = new Slumber(30.0, true);

    private static Entity goblin() {
        return Prototypes.standard().get("goblin").withPosition(HERE).withId(SELF).withVersion(1);
    }

    private static Situation turn(Entity self, double time, Memory memory, Entity... others) {
        Map<String, Entity> entities = new HashMap<>(Map.of(SELF, self));
        for (Entity other : others) {
            entities.put(OTHER, other.withId(OTHER).withVersion(1));
        }
        return new Situation(new TurnFrame(AREA, SELF, 1, time), self,
                AreaView.of(AREA, new Area("room", time), entities), Factions.standard(), memory);
    }

    private static boolean falls(double time, Memory memory, Entity... others) {
        return SLUMBER.options(turn(goblin(), time, memory, others)).taken();
    }

    @Test
    void itCountsFromItsFirstTurnAndAnewEachTimeItHasSlept() {
        assertThat(falls(500.0, Memory.NONE)).as("its first turn").isFalse();
        Mind first = SLUMBER.options(turn(goblin(), 10.0, Memory.NONE)).mind();
        assertThat(first).isEqualTo(AWAKE);
        assertThat(SLUMBER.options(turn(goblin(), 25.0, Memory.NONE.withMind(first))).mind()).isEqualTo(first);
        assertThat(falls(39.9, Memory.NONE.withMind(first))).isFalse();
        assertThat(falls(40.0, Memory.NONE.withMind(first))).isTrue();
        Plan sleep = SLUMBER.options(turn(goblin(), 40.0, Memory.NONE.withMind(first))).minded().getFirst();
        assertThat(sleep.actionSpec()).isEqualTo(Sleep.specFor());
        assertThat(falls(500.0, Memory.NONE.withMind(sleep.mind()))).as("it has just woken").isFalse();
    }

    @Test
    void whatItSawHeardOrFeltKeepsItUpForAsLong() {
        Heard noise = new Heard(Noise.Kind.FIGHT, 2.0, Compass.EAST, 25.0);
        List<Memory> stirred = List.of(Memory.NONE.withMind(AWAKE).hearing(noise),
                new Memory(List.of(new LastSeen(OTHER, THERE, 25.0)), AWAKE),
                Memory.NONE.withMind(AWAKE.alarmedAt(25.0)),
                Memory.NONE.withMind(AWAKE).attacked(new UnseenAttack(Compass.EAST, 25.0)));
        assertThat(stirred).noneMatch(memory -> falls(54.9, memory)).allMatch(memory -> falls(55.0, memory));
    }

    @Test
    void aCharacterInSightOrOneToFollowKeepsItUp() {
        Memory quiet = Memory.NONE.withMind(AWAKE);
        assertThat(falls(100.0, quiet, new Npc("hermit", "hermit").withPosition(THERE))).isFalse();
        assertThat(falls(100.0, quiet, Prototypes.standard().get("goblin").withPosition(THERE)))
                .as("its own kind doesn't").isTrue();
        Stairs stairs = (Stairs) Stairs.down("stairs").withTo(SELF, AREA).withPosition(THERE);
        assertThat(falls(100.0, quiet, stairs.withTaken(new Stairs.Taken(OTHER, "player", 95.0)))).isFalse();
        assertThat(falls(100.0, quiet, stairs.withTaken(new Stairs.Taken(OTHER, "player", 80.0)))).isTrue();
    }

    @Test
    void oneThatFleesStaysAwake() {
        assertThat(falls(100.0, Memory.NONE.withMind(AWAKE.in(Mind.Mode.FLEE, 60.0)))).isFalse();
    }

    @Test
    void oneThatCannotSleepOrMayNotNeverDoesAndKeepsNothingInMindForIt() {
        Memory quiet = Memory.NONE.withMind(AWAKE);
        Situation old = turn(goblin().withActions(List.of("step", "wait")), 100.0, quiet);
        assertThat(SLUMBER.options(old).taken()).as("made before mobs could").isFalse();
        assertThat(SLUMBER.options(turn(old.entity(), 100.0, Memory.NONE)).mind()).isNull();
        assertThat(new Slumber(30.0, false).options(turn(goblin(), 100.0, quiet)).taken()).isFalse();
    }
}
