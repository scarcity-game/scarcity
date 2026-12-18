package com.pessimisticit.scarcity.world.model.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;

/** A studded armour: a {@link BodyArmour}. */
public final class StuddedArmour extends BodyArmour {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "studded-armour";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public StuddedArmour() {
        super(PROTOTYPE, "studded armour", 8000.0,
                new ArmourStats(new Protection(4.5, 3.0, 4.5), 0.6));
    }
}
