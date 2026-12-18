package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.item.Legwear;

/** A greaves: a {@link Legwear}. */
public final class Greaves extends Legwear {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "greaves";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Greaves() {
        super(PROTOTYPE, "greaves", 3500.0,
                new ArmourStats(new Protection(10.0, 9.0, 7.0), 0.15));
    }
}
