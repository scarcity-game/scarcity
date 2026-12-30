package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Hafted;

/** A great club: a {@link Hafted}. */
public final class GreatClub extends Hafted {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "great-club";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public GreatClub() {
        super(PROTOTYPE, "great club", 4500.0, TWO_HANDED,
                new WeaponStats("clubs", 5.5, DamageTypes.BLUDGEONING, 0.9, 1.0,
                        1.6, 0.0, null));
    }
}
