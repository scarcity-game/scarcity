package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.mob.Species;

/**
 * A mob drawn as the {@code skeleton} sprite category, which is also its body
 * {@link com.pessimisticit.scarcity.world.model.Category}: what it can wear ({@code /categories.json}) and which colour
 * slots its appearance paints.
 */
public abstract class Skeletal extends Species {

    /** The category's name. */
    public static final String CATEGORY = "skeleton";

    protected Skeletal(String prototype, String name) {
        super(prototype, name, CATEGORY);
    }
}
