package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.item.BodyArmour;

/** A ring mail: a {@link BodyArmour}. */
public final class RingMail extends BodyArmour {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "ring-mail";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public RingMail() {
        super(PROTOTYPE, "ring mail", 10000.0,
                new ArmourStats(new Protection(6.0, 3.5, 3.0), 0.6));
    }
}
