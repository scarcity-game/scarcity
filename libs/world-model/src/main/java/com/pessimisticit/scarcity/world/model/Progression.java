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

    /** The highest level a character reaches; experience past it is lost. */
    public static final int MAX_LEVEL = 64;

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

    /**
     * How much more a kill is worth, and a level takes, for each level higher: both grow alike, so a kill of one's own
     * level is the same share of a level at any level, and a character's level follows how deep it fights more than how
     * many it kills.
     */
    public static final double GROWTH = 1.3;

    /**
     * What a high level takes, in kills of an equal of that level ({@link #EQUAL}); a low one takes less
     * ({@link #youth}). Most mobs are far less than an equal, so it is about nine of them.
     */
    public static final double KILLS_PER_LEVEL = 4.0;

    /**
     * How much sooner a low level comes: a level takes {@code 1 + YOUTH / level} times less. A new character starts
     * out stronger than its level says, so what it kills there is worth less.
     */
    public static final double YOUTH = 1.5;

    /** The challenge of a character's equal: a fight with it costs one its whole hp for each kill, on average. */
    public static final double EQUAL = 1.0;

    /** The speed, in m/s, of something that walks: a kill's worth is unchanged by it. */
    private static final double USUAL_SPEED = 1.0;

    /** The character level: the floor of {@code level}, at least 1 (a level varied below 1.0 is still level 1). */
    public int characterLevel() {
        return (int) Math.max(1.0, Math.floor(level));
    }

    /**
     * The experience the death of a creature of this exact level is worth: {@code challenge × pace × GROWTH^level}.
     *
     * @param challenge how hard its kind is for a character of its level ({@code Species.challenge})
     * @param speed its speed, in m/s
     */
    public double worth(double challenge, double speed) {
        return challenge * pace(speed) * Math.pow(GROWTH, level);
    }

    /**
     * What a creature's speed multiplies its worth by, since a fast one can't be outrun: 1 at the usual speed, half for
     * one that can't move, and halfway between 1 and the speed's own ratio otherwise.
     */
    private static double pace(double speed) {
        return (1 + speed / USUAL_SPEED) / 2;
    }

    /**
     * The experience the whole character level of this one takes to cross: {@code KILLS_PER_LEVEL × GROWTH^level /
     * youth}, of the character level.
     */
    public double toNext() {
        return KILLS_PER_LEVEL * Math.pow(GROWTH, characterLevel()) / youth();
    }

    /** What divides the experience its character level takes: {@code 1 + YOUTH / level}. */
    public double youth() {
        return 1 + YOUTH / characterLevel();
    }

    /** Whether there is no next level: {@link #MAX_LEVEL} is reached. */
    public boolean highest() {
        return level >= MAX_LEVEL;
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
     * over at the new level's, so one big share crosses several levels. It stops at {@link #MAX_LEVEL}.
     */
    public double advance(double share) {
        Progression now = this;
        double unspent = share;
        while (unspent > 0 && !now.highest()) {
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
