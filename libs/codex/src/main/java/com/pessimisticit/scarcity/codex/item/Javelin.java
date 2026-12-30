package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Polearm;

/** A javelin: a {@link Polearm}. */
public final class Javelin extends Polearm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "javelin";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Javelin() {
        super(PROTOTYPE, "javelin", 700.0, ONE_HANDED,
                new WeaponStats("spears", 1.8, DamageTypes.PIERCING, 1.0, 1.0,
                        0.9, 0.5, null));
        makeThrowable();
    }
}
