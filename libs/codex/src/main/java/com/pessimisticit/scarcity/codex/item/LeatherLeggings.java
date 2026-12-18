package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.item.Legwear;

/** A leather leggings: a {@link Legwear}. */
public final class LeatherLeggings extends Legwear {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "leather-leggings";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public LeatherLeggings() {
        super(PROTOTYPE, "leather leggings", 1800.0,
                new ArmourStats(new Protection(3.0, 2.0, 3.5), 0.15));
    }
}
