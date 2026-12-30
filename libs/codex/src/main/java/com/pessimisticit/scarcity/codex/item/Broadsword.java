package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Blade;

/** A broadsword: a {@link Blade}. */
public final class Broadsword extends Blade {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "broadsword";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Broadsword() {
        super(PROTOTYPE, "broadsword", 1800.0, ONE_HANDED,
                new WeaponStats("swords", 3.2, new DamageTypes(0.75, 0.25, 0.0), 0.95, 0.85,
                        1.3, 0.2, null));
    }
}
