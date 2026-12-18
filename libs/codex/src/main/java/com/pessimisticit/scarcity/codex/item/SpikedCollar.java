package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.item.Jewellery;

/** A spiked collar: a {@link Jewellery}. */
public final class SpikedCollar extends Jewellery {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "spiked-collar";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public SpikedCollar() {
        super(PROTOTYPE, "spiked collar", 400.0, Slot.NECK);
    }
}
