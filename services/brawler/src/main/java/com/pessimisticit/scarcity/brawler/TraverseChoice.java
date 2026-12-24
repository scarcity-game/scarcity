package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.hunting.Trail;
import com.pessimisticit.scarcity.world.model.rules.Traverse;
import org.springframework.stereotype.Component;

/** {@code traverse} the stairs whoever it was after left by, once they are in reach ({@link Trail}). */
@Component
public final class TraverseChoice implements Choice {

    private final Trail trail;

    public TraverseChoice(Trail trail) {
        this.trail = trail;
    }

    @Override
    public String name() {
        return Traverse.NAME;
    }

    @Override
    public Plan plan(Situation situation) {
        return trail.plan(situation, Traverse.NAME);
    }
}
