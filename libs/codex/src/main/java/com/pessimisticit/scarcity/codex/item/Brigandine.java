package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.item.BodyArmour;

/** A brigandine: a {@link BodyArmour}. */
public final class Brigandine extends BodyArmour {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "brigandine";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Brigandine() {
        super(PROTOTYPE, "brigandine", 15000.0,
                new ArmourStats(new Protection(7.0, 6.0, 5.0), 0.65));
    }
}
