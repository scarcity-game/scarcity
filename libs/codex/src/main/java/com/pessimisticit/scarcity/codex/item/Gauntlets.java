package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.item.Handwear;

/** A gauntlets: a {@link Handwear}. */
public final class Gauntlets extends Handwear {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "gauntlets";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Gauntlets() {
        super(PROTOTYPE, "gauntlets", 1000.0,
                new ArmourStats(new Protection(8.0, 7.0, 6.0), 0.08));
    }
}
