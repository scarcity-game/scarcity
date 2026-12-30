package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Blade;

/** A knife: a {@link Blade}. */
public final class Knife extends Blade {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "knife";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Knife() {
        super(PROTOTYPE, "knife", 200.0, ONE_HANDED,
                new WeaponStats("daggers", 0.8, new DamageTypes(0.5, 0.5, 0.0), 1.15, 0.2,
                        0.5, 0.9, null));
        makeThrowable();
    }
}
