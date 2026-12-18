package com.pessimisticit.scarcity.combat.sim;

import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.Wielding;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/** What a combatant carries, as the game makes it: items with ids, a weapon's and armour's values drawn (unlogged). */
record Gear(List<Item> items) {

    Gear {
        items = List.copyOf(items);
    }

    /**
     * One equipped item of each of {@code prototypes}, as a kit's item is made: its mass, then its weapon and armour,
     * drawn around the prototype's ({@link Draws#vary}, {@link Item#varied}). Ids start at {@code firstItem}.
     */
    static Gear loadout(List<String> prototypes, int firstItem, RandomGenerator rng) {
        List<Item> made = new ArrayList<>();
        for (String prototype : prototypes) {
            double mass = Draws.vary(rng, ItemPrototypes.get(prototype).mass(), Draws.VARIATION).value();
            made.add(ItemPrototypes.get(prototype).of(mass).varied(rng).withEquipped(true));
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

    /**
     * {@code creature} wielding the weapon of the equipped main-hand item and wearing the armour of the equipped items,
     * as the engine keeps it for a creature with items.
     */
    Creature fitted(Creature creature) {
        Wielding wielding = items.stream()
                .filter(item -> item.equipped() && item.weapon() != null && item.slots().contains(Slot.HAND_MAIN))
                .findFirst()
                .map(item -> new Wielding(item.weapon(), item.mass()))
                .orElse(null);
        Protection worn = items.stream()
                .filter(item -> item.equipped() && item.armour() != null)
                .map(item -> item.armour().worn())
                .reduce(Protection::plus)
                .orElse(null);
        return creature.withWielding(wielding).withWornProtection(worn);
    }
}
