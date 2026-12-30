package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Blade;

/** A great axe: a {@link Blade}. */
public final class GreatAxe extends Blade {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "great-axe";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public GreatAxe() {
        super(PROTOTYPE, "great axe", 4000.0, TWO_HANDED,
                new WeaponStats("axes", 5.0, new DamageTypes(0.85, 0.0, 0.15), 0.85, 1.2,
                        1.9, 0.0, null));
    }
}
