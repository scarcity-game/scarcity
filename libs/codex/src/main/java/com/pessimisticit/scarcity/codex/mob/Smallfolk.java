package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.List;

/**
 * A mob drawn as the {@code smallfolk} sprite category, which is also its body
 * {@link com.pessimisticit.scarcity.world.model.Category}: what it can wear ({@code /categories.json}) and which colour
 * slots its appearance paints.
 */
public abstract class Smallfolk extends Species {

    /** The category's name. */
    public static final String CATEGORY = "smallfolk";

    protected Smallfolk(String prototype, String name) {
        super(prototype, name, CATEGORY);
    }

    @Override
    protected List<String> voices() {
        return List.of("yap");
    }
}
