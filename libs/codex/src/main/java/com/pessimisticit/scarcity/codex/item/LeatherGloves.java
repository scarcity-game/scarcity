package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.item.Handwear;

/** A leather gloves: a {@link Handwear}. */
public final class LeatherGloves extends Handwear {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "leather-gloves";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public LeatherGloves() {
        super(PROTOTYPE, "leather gloves", 300.0,
                new ArmourStats(new Protection(2.0, 1.5, 2.5), 0.05));
    }
}
