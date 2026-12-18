package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.item.Jewellery;

/** A copper ring: a {@link Jewellery}. */
public final class CopperRing extends Jewellery {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "copper-ring";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public CopperRing() {
        super(PROTOTYPE, "copper ring", 8.0, Slot.RING);
    }
}
