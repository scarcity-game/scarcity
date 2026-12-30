package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Hafted;

/** A club: a {@link Hafted}. */
public final class Club extends Hafted {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "club";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Club() {
        super(PROTOTYPE, "club", 1200.0, ONE_HANDED,
                new WeaponStats("clubs", 1.8, DamageTypes.BLUDGEONING, 1.0, 0.6,
                        1.0, 0.1, null));
    }
}
