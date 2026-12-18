package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.item.Jewellery;

/** An amulet: a {@link Jewellery}. */
public final class Amulet extends Jewellery {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "amulet";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Amulet() {
        super(PROTOTYPE, "amulet", 40.0, Slot.NECK);
    }
}
