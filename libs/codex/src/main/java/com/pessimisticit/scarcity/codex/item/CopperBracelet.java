package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.item.Jewellery;

/** A copper bracelet: a {@link Jewellery}. */
public final class CopperBracelet extends Jewellery {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "copper-bracelet";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public CopperBracelet() {
        super(PROTOTYPE, "copper bracelet", 60.0, Slot.BRACELET);
    }
}
