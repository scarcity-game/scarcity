package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Blade;

/** A rapier: a {@link Blade}. */
public final class Rapier extends Blade {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "rapier";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Rapier() {
        super(PROTOTYPE, "rapier", 1000.0, ONE_HANDED,
                new WeaponStats("swords", 2.0, new DamageTypes(0.1, 0.9, 0.0), 1.15, 1.0,
                        0.9, 0.8, null));
    }
}
