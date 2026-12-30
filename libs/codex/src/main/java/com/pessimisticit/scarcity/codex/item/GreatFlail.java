package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Hafted;

/** A great flail: a {@link Hafted}. */
public final class GreatFlail extends Hafted {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "great-flail";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public GreatFlail() {
        super(PROTOTYPE, "great flail", 3500.0, TWO_HANDED,
                new WeaponStats("flails", 4.8, new DamageTypes(0.0, 0.2, 0.8), 0.85, 1.1,
                        1.9, 0.1, null));
    }
}
