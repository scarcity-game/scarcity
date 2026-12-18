package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.ShieldStats;
import com.pessimisticit.scarcity.world.model.item.Shield;

/** A kite shield: a {@link Shield}. */
public final class KiteShield extends Shield {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "kite-shield";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public KiteShield() {
        super(PROTOTYPE, "kite shield", 5000.0, new ArmourStats(new Protection(6.0, 6.0, 6.0), 0.3),
                new ShieldStats(0.5));
    }
}
