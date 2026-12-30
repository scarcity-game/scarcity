package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Hafted;

/** A flail: a {@link Hafted}. */
public final class Flail extends Hafted {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "flail";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Flail() {
        super(PROTOTYPE, "flail", 1800.0, ONE_HANDED,
                new WeaponStats("flails", 3.0, new DamageTypes(0.0, 0.2, 0.8), 0.9, 0.7,
                        1.3, 0.2, null));
    }
}
