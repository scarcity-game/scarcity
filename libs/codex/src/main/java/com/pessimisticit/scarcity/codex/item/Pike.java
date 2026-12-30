package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Polearm;

/** A pike: a {@link Polearm}. */
public final class Pike extends Polearm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "pike";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Pike() {
        super(PROTOTYPE, "pike", 3500.0, TWO_HANDED,
                new WeaponStats("polearms", 3.0, DamageTypes.PIERCING, 0.85, 2.4,
                        2.0, 0.3, null));
    }
}
