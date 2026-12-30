package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Blade;

/** A sabre: a {@link Blade}. */
public final class Sabre extends Blade {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "sabre";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Sabre() {
        super(PROTOTYPE, "sabre", 1100.0, ONE_HANDED,
                new WeaponStats("swords", 2.3, new DamageTypes(0.85, 0.15, 0.0), 1.0, 0.75,
                        1.0, 0.5, null));
    }
}
