package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.item.Footwear;

/** An iron boots: a {@link Footwear}. */
public final class IronBoots extends Footwear {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "iron-boots";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public IronBoots() {
        super(PROTOTYPE, "iron boots", 2500.0,
                new ArmourStats(new Protection(6.0, 5.0, 4.0), 0.1));
    }
}
