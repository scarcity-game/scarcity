package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Blade;

/** A hatchet: a {@link Blade}. */
public final class Hatchet extends Blade {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "hatchet";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Hatchet() {
        super(PROTOTYPE, "hatchet", 900.0, ONE_HANDED,
                new WeaponStats("axes", 1.6, new DamageTypes(0.85, 0.05, 0.1), 1.0, 0.4,
                        0.8, 0.3, null));
        makeThrowable();
    }
}
