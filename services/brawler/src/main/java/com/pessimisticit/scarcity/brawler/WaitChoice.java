package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.hunting.Roaming;
import com.pessimisticit.scarcity.hunting.Trail;
import com.pessimisticit.scarcity.world.model.rules.Wait;

/**
 * {@code wait}, feasible when there is nobody to fight in range or to follow ({@link Trail}) and nowhere to roam to
 * ({@link Roaming}), or nothing to do about the quarry ({@link Fight}), as with no way to it: something is in the way,
 * and waiting gives it its turn to move.
 */
public final class WaitChoice implements Choice {

    private final Fight fight;
    private final Trail trail;
    private final Roaming roaming;
    private final Wait.Params params;

    WaitChoice(Fight fight, Trail trail, Roaming roaming, double duration) {
        this.fight = fight;
        this.trail = trail;
        this.roaming = roaming;
        this.params = new Wait.Params(duration);
    }

    @Override
    public String name() {
        return Wait.INSTANCE.name();
    }

    @Override
    public Plan plan(Situation situation) {
        if (fight.on(situation)) {
            return fight.plans(situation).isEmpty() ? Plan.of(Wait.INSTANCE.spec(params))
                    : Plan.none("there is something to do about the quarry");
        }
        if (trail.plan(situation).feasible()) {
            return Plan.none("there is somebody to follow");
        }
        return roaming.plan(situation).feasible() ? Plan.none("there is somewhere to roam to")
                : Plan.of(Wait.INSTANCE.spec(params));
    }
}
