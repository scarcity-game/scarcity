package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.ShieldStats;
import com.pessimisticit.scarcity.world.model.item.Shield;

/** A tower shield: a {@link Shield}. */
public final class TowerShield extends Shield {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "tower-shield";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public TowerShield() {
        super(PROTOTYPE, "tower shield", 9000.0, new ArmourStats(new Protection(9.0, 9.0, 9.0), 0.45),
                new ShieldStats(0.7));
    }
}
