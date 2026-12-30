package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Blade;

/** A dirk: a {@link Blade}. */
public final class Dirk extends Blade {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "dirk";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Dirk() {
        super(PROTOTYPE, "dirk", 550.0, ONE_HANDED,
                new WeaponStats("daggers", 1.5, new DamageTypes(0.1, 0.9, 0.0), 1.05, 0.35,
                        0.65, 0.8, null));
    }
}
