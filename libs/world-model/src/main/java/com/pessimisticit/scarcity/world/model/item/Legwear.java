package com.pessimisticit.scarcity.world.model.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Slot;

/** Armour worn on the legs: leggings, chausses and greaves. */
public abstract class Legwear extends Armour {

    protected Legwear(String prototype, String name, double grams, ArmourStats armour) {
        super(prototype, name, grams, Slot.LEGS, armour);
    }
}
