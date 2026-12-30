package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.hunting.Quarry;
import com.pessimisticit.scarcity.hunting.Roaming;
import com.pessimisticit.scarcity.hunting.Trail;
import com.pessimisticit.scarcity.world.model.rules.Step;

/**
 * {@code step}, the one choice for every way of stepping, as {@code controller.weights} are by action
 * name: go for the quarry ({@link Fight}) when there is one in range; with none, go to the stairs it
 * left by ({@link Trail}), or roam ({@link RoamChoice}). They never apply together, so at most one is feasible.
 */
public final class StepChoice implements Choice {

    private final Choice chase;
    private final Trail trail;
    private final Choice roam;

    StepChoice(Fight fight, Quarry quarry, Trail trail, Roaming roaming) {
        this.chase = new FightChoice(name(), fight);
        this.trail = trail;
        this.roam = new RoamChoice(quarry, trail, roaming);
    }

    @Override
    public String name() {
        return Step.INSTANCE.name();
    }

    @Override
    public Plan plan(Situation situation) {
        Plan chasing = chase.plan(situation);
        if (chasing.feasible()) {
            return chasing;
        }
        Plan following = trail.plan(situation, name());
        return following.feasible() ? following : roam.plan(situation);
    }
}
