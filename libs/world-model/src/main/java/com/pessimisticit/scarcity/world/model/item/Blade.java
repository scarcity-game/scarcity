package com.pessimisticit.scarcity.world.model.item;

import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import java.util.List;

/** A weapon with an edge along its length: swords, daggers and axes. */
public abstract class Blade extends Weapon {

    protected Blade(String prototype, String name, double grams, List<Slot> slots, WeaponStats weapon) {
        super(prototype, name, grams, slots, weapon);
    }
}
