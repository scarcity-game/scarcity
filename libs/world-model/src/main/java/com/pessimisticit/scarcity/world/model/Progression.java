package com.pessimisticit.scarcity.world.model;

/**
 * How characters gain levels (docs/resources.md, "Attributes"): the constants and the pure arithmetic of the
 * experience rules. A creature's {@code level} is a float whose floor is its character level
 * ({@link Attributes#characterLevel()}, at least 1) and whose fraction is its progress to the next. There is no
 * randomness here.
 */
public final class Progression {

    /** The level an entity starts at. */
    public static final double START = 1.0;

    /** The power of the character level that weights a share of a kill's experience: 3, so level 10 beside level 1 takes 99.9%. */
    public static final int SPLIT_POWER = 3;

    /** The skill points (to spend, #1486) each new character level gives. */
    public static final int SKILL_POINTS_PER_LEVEL = 2;

    /** The fraction of its base max hp that a creature gains per level when its prototype gives no {@code hpPerLevel}. */
    public static final double HP_PER_LEVEL_FRACTION = 0.1;

    private static final double WORTH_POWER = 2.0;
    private static final double TO_NEXT_BASE = 10.0;
    private static final double TO_NEXT_POWER = 2.5;

    private Progression() {
    }

    /** The character level of a {@code level}: its floor, and at least 1 (a species level varied below 1.0 is still level 1). */
    public static int characterLevel(double level) {
        return (int) Math.max(1.0, Math.floor(level));
    }

    /**
     * The experience a creature of character level {@code level} is worth: {@code level^2}, so a level 1 kill is worth 1
     * and a level 10 kill 100.
     */
    public static double worth(int level) {
        return Math.pow(level, WORTH_POWER);
    }

    /**
     * The experience a whole character level {@code level} takes to cross: {@code 10 × level^2.5}. At level 1 that is
     * 10 kills of equal level (each worth 1); at level 4, 320 against a worth of 16 each, 20 kills; at level 10, 3162
     * against 100, about 32.
     */
    public static double toNext(int level) {
        return TO_NEXT_BASE * Math.pow(level, TO_NEXT_POWER);
    }

    /** The weight of a creature of {@code level} in splitting a kill's experience: its character level to the {@link #SPLIT_POWER}. */
    public static double weight(double level) {
        return Math.pow(characterLevel(level), SPLIT_POWER);
    }

    /**
     * {@code level} after it gains {@code share} experience: {@code level += share / toNext(floor(level))}, and when that
     * passes the next whole number, only the experience up to it is spent at this level's rate and the rest carries
     * over at the new level's, so one big share crosses several levels.
     */
    public static double advance(double level, double share) {
        double now = level;
        double left = share;
        while (left > 0) {
            int whole = characterLevel(now);
            double rate = toNext(whole);
            double needed = (whole + 1 - now) * rate;
            if (left < needed) {
                return now + left / rate;
            }
            left -= needed;
            now = whole + 1;
        }
        return now;
    }
}
