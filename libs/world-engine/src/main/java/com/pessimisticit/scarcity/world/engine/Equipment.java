package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.Wielding;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** What a creature's items derive for it (docs/resources.md): {@code wearing}, {@code wielding}, {@code wornProtection}. */
final class Equipment {

    private final Creature creature;
    private final List<Item> held;

    Equipment(Creature creature, List<Item> held) {
        this.creature = creature;
        this.held = held;
    }

    /**
     * The creature with its {@code wearing} (the prototypes of its equipped items in slot order), {@code wielding}
     * (the weapon of its equipped main-hand item) and {@code wornProtection} (the sum of its equipped items' armour,
     * {@code protection × coverage}) from the items it holds; the same object when none changed.
     */
    Creature refreshed() {
        List<Item> equipped = held.stream()
                .filter(Item::equipped)
                .sorted(Comparator.comparing(item -> item.slots().getFirst()))
                .toList();
        List<String> wearing = equipped.stream().map(Item::prototype).toList();
        Wielding wielding = equipped.stream()
                .filter(item -> item.weapon() != null && item.slots().contains(Slot.HAND_MAIN))
                .findFirst()
                .map(item -> new Wielding(item.weapon(), item.mass()))
                .orElse(null);
        Protection worn = equipped.stream()
                .filter(item -> item.armour() != null)
                .map(item -> item.armour().worn())
                .reduce(Protection::plus)
                .orElse(null);
        if (wearing.equals(creature.wearing()) && Objects.equals(wielding, creature.wielding())
                && Objects.equals(worn, creature.wornProtection())) {
            return creature;
        }
        return creature.withWearing(wearing).withWielding(wielding).withWornProtection(worn);
    }
}
