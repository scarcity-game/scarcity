package com.pessimisticit.scarcity.world.model.item;

import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Quality;
import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * An item made to strike with (docs/items.md, "Weapons"): its {@code weapon}, from its class and varied when it
 * is made ({@link #varied}), is what a blow with it is struck with, thrown ones too if it is {@link #throwable}. Held
 * in the main hand, or in both. A category ({@link Blade}, {@link Hafted}, {@link Polearm}) narrows it; the item class
 * holds the numbers.
 */
public abstract class Weapon extends Equippable {

    /** The proc that every weapon is made with a chance of (docs/action-types.md, "Procs"). */
    public static final String CRIT = "crit";

    /** The most its chance of a {@link #CRIT} can be. */
    public static final double MOST_CRIT = 0.1;

    /** The sd of that chance's draw, as a fraction of {@link #usualCrit}: wide, so that two like weapons differ. */
    private static final double CRIT_VARIATION = 0.25;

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

    /** The same weapon with its {@code weapon} varied ({@link WeaponStats#vary}), and then its chance to crit drawn. */
    @Override
    public final Item varied(RandomGenerator rng) {
        Weapon copy = copy();
        copy.weapon = weapon.vary(rng).withProcs(Map.of(CRIT, critChance(rng)));
        copy.validate();
        return copy;
    }

    private double critChance(RandomGenerator rng) {
        return Math.min(MOST_CRIT, new Draws(rng).vary(usualCrit(quality()), CRIT_VARIATION).value());
    }

    /** What the chance of a {@link #CRIT} is drawn about for a weapon of {@code quality}; null is the common one. */
    private static double usualCrit(Quality quality) {
        return switch (quality) {
            case null -> 0.03;
            case CRUDE -> 0.02;
            case FINE -> 0.05;
            case MASTERWORK -> 0.07;
        };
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
