package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.item.Headgear;

/** An open helm: a {@link Headgear}. */
public final class OpenHelm extends Headgear {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "open-helm";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public OpenHelm() {
        super(PROTOTYPE, "open helm", 1200.0,
                new ArmourStats(new Protection(5.0, 4.0, 4.0), 0.1));
    }
}
