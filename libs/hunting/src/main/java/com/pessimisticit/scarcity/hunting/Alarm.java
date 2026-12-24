package com.pessimisticit.scarcity.hunting;

import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.rules.Yell;

/**
 * When a hunter yells (docs/actions.md, "Hearing"): as it first notices a foe itself, once per encounter, never because
 * it heard something, or mobs would keep each other awake. Its {@link Mind} has when it last had a foe in sight.
 */
public class Alarm {

    private final Quarry quarry;
    private final double quiet;

    /** @param quiet how long, in game seconds, it must have had no foe in sight for the next one to be new */
    public Alarm(Quarry quarry, double quiet) {
        this.quarry = quarry;
        this.quiet = quiet;
    }

    /** Whether it yells this turn, which comes before all else: it has a voice, and a foe in sight after none for a while. */
    public boolean yells(Situation turn) {
        if (!turn.entity().actions().contains(Yell.NAME) || quarry.target(turn).isEmpty()) {
            return false;
        }
        Mind mind = turn.memory().mind();
        return mind == null || mind.alarmed() == null || turn.turnFrame().since() - mind.alarmed() > quiet;
    }

    /**
     * What it has in mind after {@code turn}, which left it with {@code mind} (null: nothing): that it had a foe in sight,
     * if it did. Every answer to a turn with a foe has to carry it, or the hunter yells again.
     */
    public Mind after(Situation turn, Mind mind) {
        if (quarry.target(turn).isEmpty()) {
            return mind;
        }
        double now = turn.turnFrame().since();
        return (mind == null ? new Mind(Mind.Mode.HUNT, now, null, null) : mind).alarmedAt(now);
    }
}
