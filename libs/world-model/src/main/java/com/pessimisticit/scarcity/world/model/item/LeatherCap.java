package com.pessimisticit.scarcity.world.model.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;

/** A leather cap: a {@link Headgear}. */
public final class LeatherCap extends Headgear {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "leather-cap";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public LeatherCap() {
        super(PROTOTYPE, "leather cap", 350.0,
                new ArmourStats(new Protection(2.0, 1.5, 3.0), 0.1));
    }
}
