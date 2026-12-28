package com.pessimisticit.scarcity.world.model;

import com.pessimisticit.scarcity.world.model.item.Equippable;
import com.pessimisticit.scarcity.world.model.item.Prize;
import com.pessimisticit.scarcity.world.model.item.Weapon;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * What a creature's items derive for it (docs/items.md): {@code wearing}, {@code wielding}, {@code wornProtection} and
 * {@code might}. The engine refreshes it after every change to what a creature holds; a character is made with it.
 */
public final class Equipment {

    private final Creature creature;
    private final List<Item> held;

    public Equipment(Creature creature, List<Item> held) {
        this.creature = creature;
        this.held = held;
    }

    /**
     * The creature with its {@code wearing} (its equipped items in slot order: the prototype, with the quality's word
     * in front when it has one), {@code wielding} (the weapon of its equipped main-hand item) and
     * {@code wornProtection} (the sum of its equipped items' {@link Equippable#protection}) and {@code might} (the
     * greatest of its prizes' {@link Prize#might}) from the items it holds; the same object when none changed.
     */
    public Creature refreshed() {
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
        Double might = held.stream().filter(Prize.class::isInstance).map(item -> ((Prize) item).might())
                .max(Comparator.naturalOrder()).orElse(null);
        if (wearing.equals(creature.wearing()) && Objects.equals(wielding, creature.wielding())
                && Objects.equals(worn, creature.wornProtection()) && Objects.equals(might, creature.might())) {
            return creature;
        }
        return creature.withWearing(wearing).withWielding(wielding).withWornProtection(worn).withMight(might);
    }
}
