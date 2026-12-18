package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.item.Plain;

/** Rubble: a {@link Plain}. */
public final class Rubble extends Plain {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "rubble";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Rubble() {
        super(PROTOTYPE, "rubble", Measure.MASS, 30.0);
    }
}
