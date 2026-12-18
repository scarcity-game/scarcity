package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.item.Armour;

/** A cloak: an {@link Armour}. */
public final class Cloak extends Armour {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "cloak";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Cloak() {
        super(PROTOTYPE, "cloak", 1200.0, Slot.CLOAK,
                new ArmourStats(new Protection(0.5, 0.3, 1.0), 0.3));
    }
}
