package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.mob.Species;

/**
 * A mob drawn as the {@code feline} sprite category, which is also its body
 * {@link com.pessimisticit.scarcity.world.model.Category}: what it can wear ({@code /categories.json}) and which colour
 * slots its appearance paints.
 */
public abstract class Feline extends Species {

    /** The category's name. */
    public static final String CATEGORY = "feline";

    protected Feline(String prototype, String name) {
        super(prototype, name, CATEGORY);
    }

    /** It has a voice to yell with. */
    @Override
    public boolean voiced() {
        return true;
    }
}
