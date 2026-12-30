package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Hafted;

/** A morning star: a {@link Hafted}. */
public final class MorningStar extends Hafted {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "morning-star";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public MorningStar() {
        super(PROTOTYPE, "morning star", 2000.0, ONE_HANDED,
                new WeaponStats("maces", 3.1, new DamageTypes(0.0, 0.35, 0.65), 0.95, 0.7,
                        1.3, 0.1, null));
    }
}
