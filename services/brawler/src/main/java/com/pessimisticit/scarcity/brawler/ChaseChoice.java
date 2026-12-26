package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.combat.Reach;
import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.hunting.Quarry;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.Optional;

/**
 * The chase half of {@link StepChoice}: {@code step} along the way to the quarry ({@link Quarry#step}), feasible while
 * it is out of reach and there is a way: toward the first waypoint, at most its step's reach
 * ({@link Entity#stepLimit}) and at most {@code brawler.step.max-distance}. The way is planned again every turn, so a
 * quarry that moved costs nothing.
 */
public final class ChaseChoice implements Choice {

    private final Quarry quarry;
    private final double maxDistance;

    ChaseChoice(Quarry quarry, double maxDistance) {
        this.quarry = quarry;
        this.maxDistance = maxDistance;
    }

    @Override
    public String name() {
        return Step.INSTANCE.name();
    }

    @Override
    public Plan plan(Situation situation) {
        Optional<Entity> target = quarry.target(situation);
        if (target.isEmpty()) {
            return Plan.none("nobody to fight in range");
        }
        if (new Reach(situation.entity(), target.get()).inReach(situation.areaView())) {
            return Plan.none(target.get().id() + " is in reach");
        }
        return quarry.step(situation, maxDistance).map(to -> Plan.of(Step.INSTANCE.spec(new Step.Params(to))))
                .orElseGet(() -> Plan.none("no way to " + target.get().id()));
    }
}
