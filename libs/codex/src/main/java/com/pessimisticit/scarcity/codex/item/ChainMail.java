package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.item.BodyArmour;

/** A chain mail: a {@link BodyArmour}. */
public final class ChainMail extends BodyArmour {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "chain-mail";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public ChainMail() {
        super(PROTOTYPE, "chain mail", 14000.0,
                new ArmourStats(new Protection(9.0, 5.0, 2.5), 0.65));
    }
}
