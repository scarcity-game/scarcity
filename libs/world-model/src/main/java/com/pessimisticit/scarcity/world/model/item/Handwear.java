package com.pessimisticit.scarcity.world.model.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Slot;

/** Armour worn on the hands: gloves and gauntlets. */
public abstract class Handwear extends Armour {

    protected Handwear(String prototype, String name, double grams, ArmourStats armour) {
        super(prototype, name, grams, Slot.HANDS, armour);
    }
}
