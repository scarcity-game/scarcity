package com.pessimisticit.scarcity.combat.sim;

import com.pessimisticit.scarcity.combat.Arms;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Equipment;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.item.Weapon;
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

    /**
     * The least reach {@code owner}, wearing this, may have in a fight: that of what it strikes with, and if it carries
     * anything it hasn't equipped, that of each weapon and of its bare hands, as it may change.
     */
    double leastReach(Creature owner) {
        double now = new Arms(owner).reach();
        if (items.stream().allMatch(Item::equipped)) {
            return now;
        }
        double bare = new Arms(owner.withWielding(null)).reach();
        return items.stream().filter(Weapon.class::isInstance).mapToDouble(item -> ((Weapon) item).weapon().reach())
                .reduce(Math.min(now, bare), Math::min);
    }

    /** Whether there is something in it to throw: what is equipped isn't thrown. */
    boolean throwable() {
        return items.stream().anyMatch(item -> item.throwable() && !item.equipped());
    }

    /** {@code creature} wearing and wielding what is equipped, as the engine keeps it for a creature with items. */
    Creature fitted(Creature creature) {
        return new Equipment(creature, items).refreshed(0.0);
    }
}
