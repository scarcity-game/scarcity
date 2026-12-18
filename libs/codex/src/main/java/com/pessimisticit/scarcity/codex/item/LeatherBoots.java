package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.item.Footwear;

/** A leather boots: a {@link Footwear}. */
public final class LeatherBoots extends Footwear {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "leather-boots";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public LeatherBoots() {
        super(PROTOTYPE, "leather boots", 1000.0,
                new ArmourStats(new Protection(2.0, 1.5, 2.5), 0.1));
    }
}
