package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Growth;
import java.util.random.RandomGenerator;

/** How the game makes a mob from its prototype, for a den ({@link SpawnMake}) and for a new level alike. */
public final class Spawned {

    private final Draws draws;

    /** Makes mobs with what {@code rng} draws. */
    public Spawned(RandomGenerator rng) {
        this.draws = new Draws(rng);
    }

    /**
     * {@code base} with its mass varied ({@link Draws#vary}, unlogged), and its hp times its toughness factor
     * ({@link Growth#toughenedAtMaking}). Nothing else about it varies, so that two of a kind are as dangerous (#1702).
     * Its radius is the caller's to vary, first, since where it fits depends on it. It keeps its prototype's
     * controller: the intelligence its species names.
     */
    public Entity varied(Entity base) {
        Entity mob = base.mass() == null ? base : base.withMass(draws.vary(base.mass(), Draws.VARIATION).value());
        return new Growth(mob).toughenedAtMaking();
    }
}
