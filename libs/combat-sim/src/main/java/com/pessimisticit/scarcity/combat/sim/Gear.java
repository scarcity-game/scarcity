package com.pessimisticit.scarcity.combat.sim;

import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Equipment;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/** What a combatant carries, as the game makes it: items with ids, a weapon's and armour's values drawn (unlogged). */
record Gear(List<Item> items) {

    Gear {
        items = List.copyOf(items);
    }

    /**
     * One equipped item of each of {@code templates}, made as a kit's item is ({@link ItemTemplate#make}). Ids start
     * at {@code firstItem}.
     */
    static Gear loadout(List<ItemTemplate> templates, int firstItem, RandomGenerator rng) {
        List<Item> made = new ArrayList<>();
        for (ItemTemplate template : templates) {
            made.add(template.make(rng).withEquipped(true));
        }
        return of(made, firstItem);
    }

    /** {@code items} (a kit's, already drawn and equipped where they fit), given ids from {@code firstItem}. */
    static Gear of(List<Item> items, int firstItem) {
        List<Item> identified = new ArrayList<>();
        for (Item item : items) {
            String id = "item:00000000-0000-4000-8000-%012d".formatted(firstItem + identified.size());
            identified.add(item.<Item>withId(id).withVersion(1));
        }
        return new Gear(identified);
    }

    /** {@code creature} wearing and wielding what is equipped, as the engine keeps it for a creature with items. */
    Creature fitted(Creature creature) {
        return new Equipment(creature, items).refreshed(0.0);
    }
}
