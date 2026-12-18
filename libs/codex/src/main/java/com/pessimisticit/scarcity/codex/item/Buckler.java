package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.ShieldStats;
import com.pessimisticit.scarcity.world.model.item.Shield;

/** A buckler: a {@link Shield}. */
public final class Buckler extends Shield {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "buckler";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Buckler() {
        super(PROTOTYPE, "buckler", 2000.0, new ArmourStats(new Protection(3.0, 3.0, 4.0), 0.15),
                new ShieldStats(0.3));
    }
}
