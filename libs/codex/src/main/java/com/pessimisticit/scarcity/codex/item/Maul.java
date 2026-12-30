package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Hafted;

/** A maul: a {@link Hafted}. */
public final class Maul extends Hafted {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "maul";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Maul() {
        super(PROTOTYPE, "maul", 6000.0, TWO_HANDED,
                new WeaponStats("hammers", 5.2, DamageTypes.BLUDGEONING, 0.8, 1.0,
                        2.1, 0.0, null));
    }
}
