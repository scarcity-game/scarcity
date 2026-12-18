package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.item.BodyArmour;

/** A leather armour: a {@link BodyArmour}. */
public final class LeatherArmour extends BodyArmour {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "leather-armour";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public LeatherArmour() {
        super(PROTOTYPE, "leather armour", 6500.0,
                new ArmourStats(new Protection(3.0, 2.0, 4.0), 0.6));
    }
}
