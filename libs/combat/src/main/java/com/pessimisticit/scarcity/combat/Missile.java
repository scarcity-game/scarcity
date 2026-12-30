package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.rules.AreaView;

/**
 * A throwable {@code item} in the hands of {@code thrower}, as strong as it is now ({@link Entity#affected}): how far
 * it goes and what it strikes with.
 */
public record Missile(Entity thrower, Item item) {

    static final double GRAMS_PER_KILOGRAM = 1000.0;

    /**
     * One of the {@code item} that {@code thrower} carries.
     *
     * @throws InvalidAction if it carries none of that id, or it isn't throwable
     */
    public static Missile of(AreaView areaView, String thrower, String item) {
        Item found = areaView.items().get(item);
        if (found == null || !areaView.itemsIn(thrower).contains(item)) {
            throw new InvalidAction("item: " + thrower + " carries no item " + item);
        }
        if (!found.throwable()) {
            throw new InvalidAction("item: a " + found.name() + " isn't made to be thrown");
        }
        return new Missile(areaView.peek(thrower).affected(areaView.time()), found.single());
    }

    /**
     * How far it is thrown, edge to edge: {@link Throw#RANGE} times the thrower's attributes' factor, as the item's
     * weapon splits strength and dexterity ({@link Handling#attributeFactor}).
     */
    public double range() {
        return Throw.RANGE * new Handling(thrower.attributes(), item.thrown()).attributeFactor();
    }

    /**
     * What it strikes with: the item's weapon, but with the {@code throwing} skill and a damage of
     * {@link LineAttack#THROWN_DAMAGE} × √kg.
     */
    WeaponStats weapon() {
        WeaponStats weapon = item.thrown();
        return new WeaponStats(LineAttack.THROWING,
                LineAttack.THROWN_DAMAGE * Math.sqrt(kilograms()), weapon.damageTypes(),
                weapon.accuracy(), weapon.reach(), weapon.strikeTime(), weapon.finesse(), weapon.procs());
    }

    double kilograms() {
        return item.mass() / GRAMS_PER_KILOGRAM;
    }

    /** How loud it lands, hit or miss: as a hit with the item's weapon ({@link Din}) × √kg. */
    double loudness() {
        return new Din(item.thrown().damageTypes()).hit() * Math.sqrt(kilograms());
    }
}
