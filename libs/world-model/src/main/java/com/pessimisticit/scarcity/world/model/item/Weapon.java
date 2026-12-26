package com.pessimisticit.scarcity.world.model.item;

import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Quality;
import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * An item made to strike with (docs/items.md, "Weapons"): its {@code weapon}, from its class and varied when it
 * is made ({@link #varied}), is what a blow with it is struck with, thrown ones too if it is {@link #throwable}. Held
 * in the main hand, or in both. A category ({@link Blade}, {@link Hafted}, {@link Polearm}) narrows it; the item class
 * holds the numbers.
 */
public abstract class Weapon extends Equippable {

    /** The slots of a weapon held in one hand. */
    protected static final List<Slot> ONE_HANDED = List.of(Slot.HAND_MAIN);

    /** The slots of a weapon held in both. */
    protected static final List<Slot> TWO_HANDED = List.of(Slot.HAND_MAIN, Slot.HAND_OFF);

    private WeaponStats weapon;

    protected Weapon(String prototype, String name, double grams, List<Slot> slots, WeaponStats weapon) {
        super(prototype, name, grams, slots);
        this.weapon = weapon;
    }

    /** What a blow with it is struck with. */
    public final WeaponStats weapon() {
        return weapon;
    }

    @Override
    public final WeaponStats thrown() {
        return weapon;
    }

    /** The same weapon with its {@code weapon} varied ({@link WeaponStats#vary}). */
    @Override
    public final Item varied(RandomGenerator rng) {
        Weapon copy = copy();
        copy.weapon = weapon.vary(rng);
        copy.validate();
        return copy;
    }

    /** Its damage and accuracy times the quality's. */
    @Override
    protected final void scale(Quality factors) {
        weapon = weapon.scaled(factors.damage(), factors.accuracy());
    }

    @Override
    protected void validate() {
        super.validate();
        Check.of("weapon").required(weapon);
    }
}
