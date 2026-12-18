package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.Quality;
import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.Wielding;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import com.pessimisticit.scarcity.world.model.item.Weapon;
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
     * The creature with its {@code wearing} (its equipped items in slot order: the prototype, with the quality's word in front when it has one), {@code wielding}
     * (the weapon of its equipped main-hand item) and {@code wornProtection} (the sum of its equipped items'
     * {@link Equippable#protection}) from the items it holds; the same object when none changed.
     */
    Creature refreshed() {
        List<Equippable> equipped = held.stream()
                .filter(Item::equipped)
                .map(Equippable.class::cast)
                .sorted(Comparator.comparing(item -> item.slots().getFirst()))
                .toList();
        List<String> wearing = equipped.stream().map(item -> Quality.worn(item.prototype(), item.quality())).toList();
        Wielding wielding = equipped.stream()
                .filter(item -> item instanceof Weapon && item.slots().contains(Slot.HAND_MAIN))
                .findFirst()
                .map(item -> new Wielding(((Weapon) item).weapon(), item.mass()))
                .orElse(null);
        Protection worn = equipped.stream()
                .map(Equippable::protection)
                .filter(Objects::nonNull)
                .reduce(Protection::plus)
                .orElse(null);
        if (wearing.equals(creature.wearing()) && Objects.equals(wielding, creature.wielding())
                && Objects.equals(worn, creature.wornProtection())) {
            return creature;
        }
        return creature.withWearing(wearing).withWielding(wielding).withWornProtection(worn);
    }
}
