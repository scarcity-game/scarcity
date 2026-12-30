package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Blade;

/** A dagger: a {@link Blade}. */
public final class Dagger extends Blade {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "dagger";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Dagger() {
        super(PROTOTYPE, "dagger", 450.0, ONE_HANDED,
                new WeaponStats("daggers", 1.2, new DamageTypes(0.2, 0.8, 0.0), 1.1, 0.3,
                        0.6, 0.8, null));
        makeThrowable();
    }
}
