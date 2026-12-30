package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Polearm;

/** A spear: a {@link Polearm}. */
public final class Spear extends Polearm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "spear";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Spear() {
        super(PROTOTYPE, "spear", 1800.0, ONE_HANDED,
                new WeaponStats("spears", 2.4, new DamageTypes(0.1, 0.9, 0.0), 1.0, 1.5,
                        1.2, 0.4, null));
        makeThrowable();
    }
}
