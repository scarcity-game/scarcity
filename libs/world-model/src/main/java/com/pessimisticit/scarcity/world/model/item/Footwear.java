package com.pessimisticit.scarcity.world.model.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Slot;

/** Armour worn on the feet. */
public abstract class Footwear extends Armour {

    protected Footwear(String prototype, String name, double grams, ArmourStats armour) {
        super(prototype, name, grams, Slot.BOOTS, armour);
    }
}
