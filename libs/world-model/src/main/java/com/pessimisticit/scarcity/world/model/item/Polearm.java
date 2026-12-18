package com.pessimisticit.scarcity.world.model.item;

import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import java.util.List;

/** A weapon on a long shaft: spears and polearms. */
public abstract class Polearm extends Weapon {

    protected Polearm(String prototype, String name, double grams, List<Slot> slots, WeaponStats weapon) {
        super(prototype, name, grams, slots, weapon);
    }
}
