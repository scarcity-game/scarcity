package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.ShieldStats;
import com.pessimisticit.scarcity.world.model.item.Shield;

/** A round shield: a {@link Shield}. */
public final class RoundShield extends Shield {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "round-shield";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public RoundShield() {
        super(PROTOTYPE, "round shield", 3500.0, new ArmourStats(new Protection(4.0, 4.0, 5.0), 0.2),
                new ShieldStats(0.4));
    }
}
