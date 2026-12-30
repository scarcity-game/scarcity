package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Hafted;

/** A warhammer: a {@link Hafted}. */
public final class Warhammer extends Hafted {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "warhammer";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Warhammer() {
        super(PROTOTYPE, "warhammer", 1700.0, ONE_HANDED,
                new WeaponStats("hammers", 2.9, new DamageTypes(0.0, 0.4, 0.6), 0.95, 0.6,
                        1.25, 0.0, null));
    }
}
