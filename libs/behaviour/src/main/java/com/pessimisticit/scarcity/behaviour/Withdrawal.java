package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Mind.Mode;
import java.util.List;

/**
 * Getting out of sight of a foe it can't get at (#1502). One with no way to its foe and nothing else to do about it
 * stays until it is hurt: who is in the way often moves on. Then it goes to the nearest place its foes don't see and
 * waits there, for {@code patience} game seconds or until it is as well as before, and goes to look. Its {@link Mind}
 * has how well it was ({@link Mind#stuck}), so if it finds the way still blocked it leaves again without another blow.
 */
record Withdrawal(Fight fight, Trail trail, Flight flight, double patience, Pause pause) implements Behaviour {

    @Override
    public Options options(Situation turn) {
        return withdraws(turn) ? withdraw(turn) : Options.pass(after(turn));
    }

    private boolean withdraws(Situation turn) {
        Mind mind = turn.memory().mind();
        if (mind == null || mind.stuck() == null || new Health(turn).hp() >= mind.stuck()) {
            return false;
        }
        if (fight.on(turn)) {
            return fight.cutOff(turn) && !fight.options(turn).taken();
        }
        boolean hiding = mind.mode() == Mode.FLEE && turn.turnFrame().since() - mind.since() < patience;
        return hiding && !turn.memory().lastSeen().isEmpty() && !trail.options(turn).taken();
    }

    private Options withdraw(Situation turn) {
        Mind before = turn.memory().mind();
        Mind mind = before.in(Mode.FLEE, turn.turnFrame().since());
        if (!fight.on(turn) && flight.hidden(turn)) {
            return new Options(List.of(pause.plan()), mind);
        }
        return flight.hide(turn, before.goal())
                .map(run -> new Options(List.of(run.plan()), mind.toward(run.goal())))
                .orElseGet(() -> new Options(List.of(pause.plan()), mind));
    }

    /** What it has in mind on a turn it does not withdraw. */
    private Mind after(Situation turn) {
        Mind mind = turn.memory().mind();
        double now = turn.turnFrame().since();
        Double stuck = stuck(turn, mind == null ? null : mind.stuck());
        if (mind == null && stuck == null) {
            return null;
        }
        Mind hunting = turn.mind().mode() == Mode.FLEE ? turn.mind().in(Mode.HUNT, now).leaving(mind.left())
                : turn.mind();
        return hunting.stuckAt(stuck);
    }

    /**
     * The most hp it has had since it lost the way to its foe, having had {@code before} (null: it wasn't cut off);
     * null once it has a way again or has given its foes up.
     */
    private Double stuck(Situation turn, Double before) {
        if (!fight.on(turn)) {
            return turn.memory().lastSeen().isEmpty() ? null : before;
        }
        if (!fight.cutOff(turn)) {
            return null;
        }
        double hp = new Health(turn).hp();
        return before == null ? Double.valueOf(hp) : Double.valueOf(Math.max(before, hp));
    }
}
