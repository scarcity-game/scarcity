package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.hunting.Quarry;
import com.pessimisticit.scarcity.hunting.Roaming;
import com.pessimisticit.scarcity.hunting.Trail;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.rules.Wait;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * {@code wait}, feasible when there is nobody to fight in range or to follow ({@link Trail}) and nowhere to roam to
 * ({@link Roaming}), or the quarry is out of reach with
 * no way to it ({@link Quarry#step}): something is in the way, and waiting gives it its turn to move.
 */
@Component
public final class WaitChoice implements Choice {

    private final Quarry quarry;
    private final Trail trail;
    private final Roaming roaming;
    private final double maxDistance;
    private final Wait.Params params;

    public WaitChoice(Quarry quarry, Trail trail, Roaming roaming, BrawlerProperties brawlerProperties) {
        this.quarry = quarry;
        this.trail = trail;
        this.roaming = roaming;
        this.maxDistance = brawlerProperties.stepSettings().maxDistance();
        this.params = new Wait.Params(brawlerProperties.waitSettings().duration());
    }

    @Override
    public String name() {
        return Wait.INSTANCE.name();
    }

    @Override
    public Plan plan(Situation situation) {
        Optional<Entity> target = quarry.target(situation);
        if (target.isPresent() && Strike.inReach(situation.areaView(), situation.entity(), target.get())) {
            return Plan.none(target.get().id() + " is in reach");
        }
        if (trail.plan(situation).feasible()) {
            return Plan.none("there is somebody to follow");
        }
        if (target.isEmpty() && roaming.plan(situation).feasible()) {
            return Plan.none("there is somewhere to roam to");
        }
        if (target.isPresent() && quarry.step(situation, maxDistance).isPresent()) {
            return Plan.none("there is a way to " + target.get().id());
        }
        return Plan.of(Wait.INSTANCE.spec(params));
    }
}
