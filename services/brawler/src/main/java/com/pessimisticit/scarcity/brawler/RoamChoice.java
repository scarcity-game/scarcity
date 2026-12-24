package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.hunting.Quarry;
import com.pessimisticit.scarcity.hunting.Roaming;
import com.pessimisticit.scarcity.hunting.Trail;
import com.pessimisticit.scarcity.world.model.rules.Step;

/**
 * The roam half of {@link StepChoice}: {@code step} toward a point drawn by {@link Roaming}, feasible
 * only with nobody to fight in range or to follow ({@link Trail}) and a way to the point.
 */
final class RoamChoice implements Choice {

    private final Quarry quarry;
    private final Trail trail;
    private final Roaming roaming;

    RoamChoice(Quarry quarry, Trail trail, Roaming roaming) {
        this.quarry = quarry;
        this.trail = trail;
        this.roaming = roaming;
    }

    @Override
    public String name() {
        return Step.INSTANCE.name();
    }

    @Override
    public Plan plan(Situation situation) {
        if (quarry.target(situation).isPresent()) {
            return Plan.none("there is somebody to fight");
        }
        if (trail.plan(situation).feasible()) {
            return Plan.none("there is somebody to follow");
        }
        return roaming.plan(situation);
    }
}
