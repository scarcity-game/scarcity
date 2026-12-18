package com.pessimisticit.scarcity.world.model.item;

import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import java.util.List;

/** A weapon with its weight at the end of a handle: clubs, maces, hammers, flails and staves. */
public abstract class Hafted extends Weapon {

    protected Hafted(String prototype, String name, double grams, List<Slot> slots, WeaponStats weapon) {
        super(prototype, name, grams, slots, weapon);
    }
}
