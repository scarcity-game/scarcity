package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Mind.Mode;
import com.pessimisticit.scarcity.world.model.rules.Yell;
import java.util.List;

/**
 * It yells (docs/actions.md, "Hearing") as it first notices a foe itself: once per encounter, not while it flees, and
 * never because it heard something, or mobs would keep each other awake. Its {@link Mind} has when it last had a foe in
 * sight.
 *
 * @param quiet how long, in game seconds, it must have had no foe in sight for the next one to be new
 * @param yelling whether mobs yell at all; false: they go straight for their foes
 */
record Alarm(Quarry quarry, double quiet, boolean yelling) implements Behaviour {

    @Override
    public Options options(Situation turn) {
        if (quarry.target(turn).isEmpty()) {
            return Options.pass(turn);
        }
        double now = turn.turnFrame().since();
        Mind before = turn.mind();
        boolean fresh = before.alarmed() == null || now - before.alarmed() > quiet;
        boolean voiced = yelling && turn.entity().actions().contains(Yell.NAME);
        return new Options(voiced && fresh && before.mode() != Mode.FLEE ? List.of(Plan.of(Yell.specFor())) : List.of(),
                before.alarmedAt(now));
    }
}
