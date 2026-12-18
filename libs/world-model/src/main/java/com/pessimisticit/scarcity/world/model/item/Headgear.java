package com.pessimisticit.scarcity.world.model.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Slot;

/** Armour worn on the head: caps, coifs and helms. */
public abstract class Headgear extends Armour {

    protected Headgear(String prototype, String name, double grams, ArmourStats armour) {
        super(prototype, name, grams, Slot.HEAD, armour);
    }
}
