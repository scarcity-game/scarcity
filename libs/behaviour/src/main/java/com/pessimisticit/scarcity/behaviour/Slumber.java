package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Mind.Mode;
import com.pessimisticit.scarcity.world.model.rules.Pursuit;
import com.pessimisticit.scarcity.world.model.rules.Sleep;
import java.util.List;
import java.util.Objects;
import java.util.stream.DoubleStream;
import java.util.stream.Stream;

/**
 * It falls asleep (docs/actions.md, "Dormant mobs") once it has been awake for {@code quiet} game seconds in which it
 * saw no foe, heard nothing and wasn't attacked unseen, with nobody to follow, no player's or npc's character in sight,
 * and not fleeing. Its {@link Mind} has since when it is awake.
 *
 * @param quiet how long, in game seconds, nothing may have stirred it
 * @param sleeping whether mobs sleep at all
 */
record Slumber(double quiet, boolean sleeping) implements Behaviour {

    @Override
    public Options options(Situation turn) {
        if (!sleeping || !turn.entity().actions().contains(Sleep.NAME)) {
            return Options.pass(turn);
        }
        Mind mind = turn.mind();
        if (mind.awake() == null) {
            return Options.pass(mind.awakeSince(turn.turnFrame().since()));
        }
        // It counts as awake from the turn it next has.
        return falls(turn) ? new Options(List.of(Plan.of(Sleep.specFor())), mind.awakeSince(null))
                : Options.pass(turn);
    }

    private boolean falls(Situation turn) {
        Memory memory = turn.memory();
        if (memory.mind().mode() == Mode.FLEE || turn.turnFrame().since() - stirred(memory) < quiet) {
            return false;
        }
        return turn.areaView().entities().values().stream().noneMatch(Entity::occupies)
                && new Pursuit(turn.areaView(), turn.factions(), turn.turnFrame().since()).trail(turn.entity())
                        .isEmpty();
    }

    /** When it last woke, saw a foe, heard something or was attacked unseen. */
    private static double stirred(Memory memory) {
        Mind mind = memory.mind();
        DoubleStream seen = Stream.of(mind.awake(), mind.alarmed()).filter(Objects::nonNull)
                .mapToDouble(time -> time);
        DoubleStream told = DoubleStream.concat(memory.lastSeen().stream().limit(1).mapToDouble(last -> last.time()),
                memory.heard().stream().limit(1).mapToDouble(noise -> noise.time()));
        DoubleStream felt = Stream.ofNullable(memory.unseenAttack()).mapToDouble(attack -> attack.time());
        return DoubleStream.concat(seen, DoubleStream.concat(told, felt)).max().orElseThrow();
    }
}
