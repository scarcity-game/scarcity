package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Blade;

/** A longsword: a {@link Blade}. */
public final class Longsword extends Blade {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "longsword";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Longsword() {
        super(PROTOTYPE, "longsword", 1400.0, ONE_HANDED,
                new WeaponStats("swords", 2.8, new DamageTypes(0.6, 0.4, 0.0), 1.0, 0.9,
                        1.2, 0.3, null));
    }
}
