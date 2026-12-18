package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.item.BodyArmour;

/** A padded armour: a {@link BodyArmour}. */
public final class PaddedArmour extends BodyArmour {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "padded-armour";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PaddedArmour() {
        super(PROTOTYPE, "padded armour", 5000.0,
                new ArmourStats(new Protection(3.0, 1.5, 5.0), 0.6));
    }
}
