package com.pessimisticit.scarcity.world.model;

import java.util.random.RandomGenerator;

/**
 * A creature's attributes (docs/creatures.md, "Attributes"): {@code level} (a float whose floor is the character
 * level), {@code strength}, {@code dexterity} and {@code intelligence}, each a float > 0. An entity has all four or
 * none; they are flat keys of the entity, and this record is how code reads and sets them together.
 */
public record Attributes(double level, double strength, double dexterity, double intelligence) {

    public Attributes {
        Check.of("level").positive(level);
        Check.of("strength").positive(strength);
        Check.of("dexterity").positive(dexterity);
        Check.of("intelligence").positive(intelligence);
    }

    /**
     * The character level: the floor of {@code level}, at least 1 ({@link Progression#characterLevel}). Only for what
     * comes in wholes, as a level-up does; other rules read the exact {@code level}.
     */
    public int characterLevel() {
        return new Progression(level).characterLevel();
    }

    /** These attributes at another {@code level}. */
    public Attributes withLevel(double newLevel) {
        return new Attributes(newLevel, strength, dexterity, intelligence);
    }

    /** The same with every one but the level times {@code factor}. */
    public Attributes times(double factor) {
        return new Attributes(level, factor * strength, factor * dexterity, factor * intelligence);
    }

    /** The same with this strength. */
    public Attributes withStrength(double newStrength) {
        return new Attributes(level, newStrength, dexterity, intelligence);
    }

    /** The same with this dexterity. */
    public Attributes withDexterity(double newDexterity) {
        return new Attributes(level, strength, newDexterity, intelligence);
    }

    /** Checks an entity's flat keys: all four or none, and each above 0 when there are. */
    static void checkAllOrNone(Double level, Double strength, Double dexterity, Double intelligence) {
        boolean any = level != null || strength != null || dexterity != null || intelligence != null;
        boolean all = level != null && strength != null && dexterity != null && intelligence != null;
        if (any && !all) {
            throw new IllegalArgumentException(
                    "level: an entity has level, strength, dexterity and intelligence, or none");
        }
        if (all) {
            new Attributes(level, strength, dexterity, intelligence);
        }
    }

    /**
     * What they multiply a creature's regeneration by:
     * {@code 1 + soft(strength, REGENERATION_K) + soft(dexterity, REGENERATION_K)} ({@link #regenerationGain}).
     */
    public double regenerationFactor() {
        return 1 + regenerationGain(strength) + regenerationGain(dexterity);
    }

    /** What a strength or a dexterity of {@code attribute} adds to {@link #regenerationFactor}. */
    public static double regenerationGain(double attribute) {
        return new Soft(Progression.REGENERATION_K).of(attribute);
    }

    /**
     * These attributes varied as a generated resource's are ({@link Draws#vary}, sd
     * {@link Draws#VARIATION} of each), drawn in the order strength, dexterity, intelligence. The level stays: a mob's
     * is drawn with all that follows from it ({@code Species.withLevelVaried}), and a character starts at 1.
     */
    public Attributes vary(RandomGenerator rng) {
        Draws draws = new Draws(rng);
        return new Attributes(
                level,
                draws.vary(strength, Draws.VARIATION).value(),
                draws.vary(dexterity, Draws.VARIATION).value(),
                draws.vary(intelligence, Draws.VARIATION).value());
    }
}
