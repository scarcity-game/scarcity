package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.item.Armour;

/** A hide barding: an {@link Armour}. */
public final class HideBarding extends Armour {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "hide-barding";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public HideBarding() {
        super(PROTOTYPE, "hide barding", 9000.0, Slot.BARDING,
                new ArmourStats(new Protection(3.0, 2.0, 3.5), 0.6));
    }
}
