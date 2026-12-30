package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Blade;

/** A battle axe: a {@link Blade}. */
public final class BattleAxe extends Blade {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "battle-axe";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public BattleAxe() {
        super(PROTOTYPE, "battle axe", 2000.0, ONE_HANDED,
                new WeaponStats("axes", 3.2, new DamageTypes(0.85, 0.0, 0.15), 0.95, 0.7,
                        1.3, 0.1, null));
    }
}
