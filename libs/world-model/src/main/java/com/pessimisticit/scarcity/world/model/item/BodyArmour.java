package com.pessimisticit.scarcity.world.model.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Slot;

/** Armour worn on the body, which trains its wearer's {@code armour} skill when struck at (libs/combat). */
public abstract class BodyArmour extends Armour {

    protected BodyArmour(String prototype, String name, double grams, ArmourStats armour) {
        super(prototype, name, grams, Slot.BODY, armour);
    }
}
