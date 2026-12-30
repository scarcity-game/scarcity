package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Blade;

/** A short sword: a {@link Blade}. */
public final class ShortSword extends Blade {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "short-sword";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public ShortSword() {
        super(PROTOTYPE, "short sword", 1100.0, ONE_HANDED,
                new WeaponStats("swords", 2.0, new DamageTypes(0.7, 0.3, 0.0), 1.0, 0.6,
                        1.0, 0.5, null));
    }
}
