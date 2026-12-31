package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Situation;

/**
 * One thing a mob does when it is time for it: sleep, yell at a new foe, flee, fight, look for a foe, pause. An
 * {@link Intelligence} is a list of them, made by {@link Behaviours}. It keeps nothing between turns but what it leaves
 * in the mob's {@link com.pessimisticit.scarcity.world.model.Mind}.
 */
public interface Behaviour {

    /** What it would do with {@code turn}, or that it lets it pass to the behaviour after it. */
    Options options(Situation turn);
}
