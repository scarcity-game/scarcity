package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.item.BodyArmour;

/** A scale armour: a {@link BodyArmour}. */
public final class ScaleArmour extends BodyArmour {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "scale-armour";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public ScaleArmour() {
        super(PROTOTYPE, "scale armour", 16000.0,
                new ArmourStats(new Protection(8.0, 6.0, 3.5), 0.65));
    }
}
