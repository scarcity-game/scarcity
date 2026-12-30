package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Polearm;

/** A glaive: a {@link Polearm}. */
public final class Glaive extends Polearm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "glaive";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Glaive() {
        super(PROTOTYPE, "glaive", 2800.0, TWO_HANDED,
                new WeaponStats("polearms", 3.4, new DamageTypes(0.8, 0.2, 0.0), 0.95, 1.7,
                        1.6, 0.3, null));
    }
}
