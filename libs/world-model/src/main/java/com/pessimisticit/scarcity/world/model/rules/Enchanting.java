package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import java.util.List;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;

/**
 * How items on the floor at {@code depth} come by an enchantment, one of {@code kinds} (docs/items.md, "Enchantments").
 */
record Enchanting(List<EnchantmentKind> kinds, int depth) {

    /** How many floors further down each level is at home than the one before; the first is on floor 0. */
    private static final double FLOORS_A_LEVEL = 4.0;

    /** The sd of a level's weight about its home floor, in floors. */
    private static final double SPREAD = 3.5;

    /**
     * {@code item}, if it can be worn or wielded and a kind fits it, enchanted with the chance {@code share}, and
     * always if it is worth nothing without: whether, then the kind by its rarity, then the level; all unlogged.
     */
    Item perhaps(RandomGenerator rng, Item item, double share) {
        if (!(item instanceof Equippable equippable)) {
            return item;
        }
        List<EnchantmentKind> fitting = kinds.stream().filter(kind -> kind.fits(equippable)).toList();
        Draws draws = new Draws(rng);
        double chance = equippable.takesQuality() ? share : 1.0;
        if (fitting.isEmpty() || draws.uniform(0.0, 1.0).value() >= chance) {
            return item;
        }
        EnchantmentKind kind = fitting.get(draws.categorical(
                fitting.stream().map(each -> each.rarity().weight()).toList()).value());
        int level = 1 + draws.categorical(IntStream.range(0, kind.levels()).mapToObj(this::weight).toList())
                .value();
        return equippable.withEnchantment(kind.enchantmentOf().at(level));
    }

    /** The weight of the level that is {@code above} the first. */
    private double weight(int above) {
        double off = (depth - FLOORS_A_LEVEL * above) / SPREAD;
        return Math.exp(-off * off / 2.0);
    }
}
