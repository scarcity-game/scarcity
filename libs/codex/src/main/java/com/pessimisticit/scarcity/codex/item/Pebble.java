package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.item.Plain;

/** A pebble: a {@link Plain}. */
public final class Pebble extends Plain {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "pebble";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Pebble() {
        super(PROTOTYPE, "pebble", Measure.COUNT, 30.0);
    }
}
