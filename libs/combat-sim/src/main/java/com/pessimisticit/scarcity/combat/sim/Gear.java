package com.pessimisticit.scarcity.combat.sim;

import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.Wielding;
import java.util.ArrayList;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.random.RandomGenerator;

/** A fighter's loadout as the game makes it: every item equipped, its weapon and armour varied (unlogged). */
record Gear(List<Item> items) {

    Gear {
        items = List.copyOf(items);
    }

    /** One of each of {@code prototypes}, its weapon and armour drawn around the prototype's from {@code rng}. */
    static Gear make(List<String> prototypes, RandomGenerator rng) {
        List<Item> made = new ArrayList<>();
        for (int i = 0; i < prototypes.size(); i++) {
            String id = "item:00000000-0000-4000-8000-%012d".formatted(100 + i);
            made.add(ItemPrototypes.get(prototypes.get(i)).varied(rng).withEquipped(true).<Item>withId(id)
                    .withVersion(1));
        }
        return new Gear(made);
    }

    /**
     * {@code fighter} wielding the weapon of the main-hand item and wearing the armour of the items, as the engine
     * keeps it for a creature with items.
     */
    Entity equipped(Entity fighter) {
        Wielding wielding = items.stream()
                .filter(item -> item.weapon() != null && item.slots().contains(Slot.HAND_MAIN))
                .findFirst()
                .map(item -> new Wielding(item.weapon(), item.mass()))
                .orElse(null);
        Protection worn = items.stream()
                .filter(item -> item.armour() != null)
                .map(item -> item.armour().worn())
                .reduce(Protection::plus)
                .orElse(null);
        return ((Creature) fighter).withWielding(wielding).withWornProtection(worn);
    }

    /** The items by their holder {@code holderId}; none when the loadout is empty. */
    SortedMap<String, List<Item>> heldBy(String holderId) {
        SortedMap<String, List<Item>> held = new TreeMap<>();
        if (!items.isEmpty()) {
            held.put(holderId, items);
        }
        return held;
    }
}
