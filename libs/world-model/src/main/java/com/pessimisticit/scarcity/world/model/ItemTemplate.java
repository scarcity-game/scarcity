package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import java.util.random.RandomGenerator;

/**
 * An item prototype by name ({@link ItemPrototypes}), as rules' params and kits name one, and the {@link Quality}
 * to make it with; null for the common quality.
 */
public record ItemTemplate(@JsonProperty(required = true) String prototype, Quality quality) {

    /**
     * @throws IllegalArgumentException if no item class has {@code prototype}, or a quality is given for one that
     *     takes none
     */
    public ItemTemplate {
        Check.of("prototype").text(prototype);
        prototypeItem(prototype, quality);
    }

    /** The common quality of {@code prototype}. */
    public ItemTemplate(String prototype) {
        this(prototype, null);
    }

    /** One of it, or that much of it ({@link Item#of}), of {@code grams}. */
    public Item of(double grams) {
        return prototypeItem(prototype, quality).of(grams);
    }

    /**
     * One of it as the game makes it, all unlogged: its mass drawn about its prototype's ({@link Draws#vary}), then
     * its values ({@link Item#varied}).
     */
    public Item make(RandomGenerator rng) {
        Item prototypeItem = prototypeItem(prototype, quality);
        return prototypeItem.of(new Draws(rng).vary(prototypeItem.mass(), Draws.VARIATION).value()).varied(rng);
    }

    /** {@code count} of it, each made by itself; more than 1 only of a {@code count} item. */
    public Item make(RandomGenerator rng, int count) {
        Item item = make(rng);
        for (int each = 1; each < count; each++) {
            item = item.combine(make(rng));
        }
        return item;
    }

    /** {@code prototype}'s prototype, made with {@code quality} when there is one. */
    private static Item prototypeItem(String prototype, Quality quality) {
        Item plain = ItemPrototypes.standard().get(prototype);
        if (quality == null) {
            return plain;
        }
        if (!(plain instanceof Equippable equippable)) {
            throw new IllegalArgumentException("quality: a " + prototype + " is made with none");
        }
        return equippable.withQuality(quality);
    }
}
