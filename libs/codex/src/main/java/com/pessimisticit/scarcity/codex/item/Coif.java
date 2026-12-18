package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.item.Headgear;

/** A coif: a {@link Headgear}. */
public final class Coif extends Headgear {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "coif";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Coif() {
        super(PROTOTYPE, "coif", 800.0,
                new ArmourStats(new Protection(6.0, 3.5, 1.5), 0.08));
    }
}
