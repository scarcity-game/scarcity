package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.item.Headgear;

/** A great helm: a {@link Headgear}. */
public final class GreatHelm extends Headgear {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "great-helm";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public GreatHelm() {
        super(PROTOTYPE, "great helm", 2500.0,
                new ArmourStats(new Protection(9.0, 8.0, 7.0), 0.15));
    }
}
