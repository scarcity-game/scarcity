package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Polearm;

/** A halberd: a {@link Polearm}. */
public final class Halberd extends Polearm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "halberd";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Halberd() {
        super(PROTOTYPE, "halberd", 3200.0, TWO_HANDED,
                new WeaponStats("polearms", 4.0, new DamageTypes(0.55, 0.35, 0.1), 0.9, 1.7,
                        1.8, 0.2, null));
    }
}
