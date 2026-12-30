package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Hafted;

/** A mace: a {@link Hafted}. */
public final class Mace extends Hafted {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "mace";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Mace() {
        super(PROTOTYPE, "mace", 1600.0, ONE_HANDED,
                new WeaponStats("maces", 2.6, new DamageTypes(0.0, 0.1, 0.9), 1.0, 0.6,
                        1.2, 0.1, null));
    }
}
