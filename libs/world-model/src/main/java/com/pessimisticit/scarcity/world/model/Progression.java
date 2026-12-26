package com.pessimisticit.scarcity.world.model;

/**
 * A creature's {@code level}, and how characters gain levels (docs/creatures.md, "Attributes"): the constants and the
 * pure arithmetic of the experience rules. The level is a float whose floor is the character level
 * ({@link #characterLevel()}, at least 1) and whose fraction is the progress to the next. There is no
 * randomness here.
 */
public record Progression(double level) {

    /** The level an entity starts at. */
    public static final double START = 1.0;

    /**
     * The power of the level that weights a share of a kill's experience: 3, so level 10 beside level 1 takes 99.9%.
     */
    public static final int SPLIT_POWER = 3;

    /** The skill points (to spend, #1486) each new character level gives. */
    public static final int SKILL_POINTS_PER_LEVEL = 2;

    /**
     * The fraction of its base max hp that a creature gains per level when its prototype gives no {@code hpPerLevel}.
     */
    public static final double HP_PER_LEVEL_FRACTION = 0.1;

    /** The skill that raises max hp: discovered by being hurt, trained with skill points like the rest. */
    public static final String TOUGHNESS = "toughness";

    /**
     * The {@code k} of toughness's {@link Soft} curve: toughness 9 multiplies max hp by {@code 1 + ln 2}, about 1.69.
     */
    public static final double TOUGHNESS_K = 9.0;

    /**
     * The share of its max hp a creature regains each game second when its race or species gives no
     * {@code regeneration}, before its attributes raise it ({@link Attributes#regenerationFactor}): whole in 500 s.
     */
    public static final double REGENERATION = 0.002;

    /**
     * The usual share of a creature's regeneration that a blow can't hold back, when its species names none
     * ({@link Creature#regenerationWhenStruck}).
     */
    public static final double REGENERATION_WHEN_STRUCK = 0.1;

    /** The {@code k} of strength's and dexterity's {@link Soft} curves in {@link Attributes#regenerationFactor}. */
    public static final double REGENERATION_K = 10.0;

    /** What level 1 takes to cross ({@link #toNext}). */
    public static final double TO_NEXT_BASE = 10.0;

    /** The power of the character level that {@link #toNext} grows by. */
    public static final double TO_NEXT_POWER = 2.5;

    private static final double WORTH_POWER = 2.0;

    /** The character level: the floor of {@code level}, at least 1 (a level varied below 1.0 is still level 1). */
    public int characterLevel() {
        return (int) Math.max(1.0, Math.floor(level));
    }

    /**
     * The experience the death of a creature of this level is worth: {@code level^2}, of its exact level, so a
     * level 1 kill is worth 1, a level 0.5 kill 0.25 and a level 10 kill 100.
     */
    public double worth() {
        return Math.pow(level, WORTH_POWER);
    }

    /**
     * The experience the whole character level of this one takes to cross: {@code 10 × level^2.5}. At level 1 that is
     * 10 kills of equal level (each worth 1); at level 4, 320 against a worth of 16 each, 20 kills; at level 10, 3162
     * against 100, about 32.
     */
    public double toNext() {
        return TO_NEXT_BASE * Math.pow(characterLevel(), TO_NEXT_POWER);
    }

    /** The experience still needed to reach the next character level: the part of {@link #toNext} left. */
    public double left() {
        return (characterLevel() + 1 - level) * toNext();
    }

    /** The weight of this level in splitting a kill's experience: its exact level to the {@link #SPLIT_POWER}. */
    public double weight() {
        return Math.pow(level, SPLIT_POWER);
    }

    /**
     * The level after it gains {@code share} experience: {@code level += share / toNext(floor(level))}, and when that
     * passes the next whole number, only the experience up to it is spent at this level's rate and the rest carries
     * over at the new level's, so one big share crosses several levels.
     */
    public double advance(double share) {
        Progression now = this;
        double unspent = share;
        while (unspent > 0) {
            double needed = now.left();
            if (unspent < needed) {
                return now.level + unspent / now.toNext();
            }
            unspent -= needed;
            now = new Progression(now.characterLevel() + 1);
        }
        return now.level;
    }
}
