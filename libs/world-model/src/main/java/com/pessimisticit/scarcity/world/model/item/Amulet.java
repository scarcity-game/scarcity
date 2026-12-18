package com.pessimisticit.scarcity.world.model.item;

import com.pessimisticit.scarcity.world.model.Slot;

/** An amulet: a {@link Jewellery}. */
public final class Amulet extends Jewellery {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "amulet";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Amulet() {
        super(PROTOTYPE, "amulet", 40.0, Slot.NECK);
    }
}
