package com.pessimisticit.scarcity.world.model.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;

/** A greatsword: a {@link Blade}. */
public final class Greatsword extends Blade {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "greatsword";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Greatsword() {
        super(PROTOTYPE, "greatsword", 3200.0, TWO_HANDED,
                new WeaponStats("swords", 4.8, new DamageTypes(0.65, 0.35, 0.0), 0.9, 1.3,
                        1.9));
    }
}
