package com.pessimisticit.scarcity.world.model.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;

/** A plate armour: a {@link BodyArmour}. */
public final class PlateArmour extends BodyArmour {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "plate-armour";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PlateArmour() {
        super(PROTOTYPE, "plate armour", 22000.0,
                new ArmourStats(new Protection(12.0, 11.0, 9.0), 0.75));
    }
}
