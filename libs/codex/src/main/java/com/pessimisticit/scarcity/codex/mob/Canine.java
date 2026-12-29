package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.List;

/**
 * A mob drawn as the {@code canine} sprite category, which is also its body
 * {@link com.pessimisticit.scarcity.world.model.Category}: what it can wear ({@code /categories.json}) and which colour
 * slots its appearance paints.
 */
public abstract class Canine extends Species {

    /** The category's name. */
    public static final String CATEGORY = "canine";

    protected Canine(String prototype, String name) {
        super(prototype, name, CATEGORY);
    }

    /** It hunts with others of its species. */
    @Override
    public boolean packs() {
        return true;
    }

    @Override
    protected List<String> voices() {
        return List.of("howl");
    }
}
