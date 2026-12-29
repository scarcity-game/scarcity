package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.item.Armour;
import com.pessimisticit.scarcity.world.model.item.Shield;
import com.pessimisticit.scarcity.world.model.item.Weapon;

/** An enchanted item that every game has on one of its first floors, wherever its draws put it (docs/areas.md). */
public enum Promise {
    WEAPON,
    ARMOUR;

    /** Whether {@code item} is of the kind promised. */
    boolean keptBy(Item item) {
        return switch (this) {
            case WEAPON -> item instanceof Weapon;
            case ARMOUR -> item instanceof Armour || item instanceof Shield;
        };
    }
}
