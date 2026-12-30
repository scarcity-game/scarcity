package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Hafted;

/** A quarterstaff: a {@link Hafted}. */
public final class Quarterstaff extends Hafted {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "quarterstaff";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Quarterstaff() {
        super(PROTOTYPE, "quarterstaff", 1500.0, TWO_HANDED,
                new WeaponStats("staves", 2.0, DamageTypes.BLUDGEONING, 1.1, 1.4,
                        0.9, 0.5, null));
    }
}
