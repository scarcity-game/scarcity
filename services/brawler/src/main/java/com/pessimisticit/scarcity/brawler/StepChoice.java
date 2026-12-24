package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.hunting.Quarry;
import com.pessimisticit.scarcity.hunting.Roaming;
import com.pessimisticit.scarcity.hunting.Trail;
import com.pessimisticit.scarcity.world.model.rules.Step;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * {@code step}, the one choice for every way of stepping, as {@code controller.weights} are by action
 * name: chase the quarry ({@link ChaseChoice}) when there is one in range; with none, go to the stairs it
 * left by ({@link Trail}), or roam ({@link RoamChoice}). They never apply together, so at most one is feasible.
 */
@Component
public final class StepChoice implements Choice {

    private final Choice chase;
    private final Trail trail;
    private final Choice roam;

    @Autowired
    public StepChoice(Quarry quarry, Trail trail, Roaming roaming, BrawlerProperties brawlerProperties) {
        this(new ChaseChoice(quarry, brawlerProperties.stepSettings().maxDistance()), trail,
                new RoamChoice(quarry, trail, roaming));
    }

    StepChoice(Choice chase, Trail trail, Choice roam) {
        this.chase = chase;
        this.trail = trail;
        this.roam = roam;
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
