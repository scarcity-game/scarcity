package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.item.Legwear;

/** A mail chausses: a {@link Legwear}. */
public final class MailChausses extends Legwear {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "mail-chausses";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public MailChausses() {
        super(PROTOTYPE, "mail chausses", 3500.0,
                new ArmourStats(new Protection(7.0, 4.0, 2.0), 0.15));
    }
}
