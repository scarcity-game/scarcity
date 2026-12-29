package com.pessimisticit.scarcity.world.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * An entity's {@code skills} map (docs/creatures.md, "Skills"): unmodifiable, in the order given, each level a number
 * >= 0 under a non-blank name.
 *
 * @param levels null reads as none
 */
public record Skills(Map<String, Double> levels) {

    public Skills {
        Map<String, Double> checked = new LinkedHashMap<>();
        if (levels != null) {
            levels.forEach((name, value) -> checked.put(Check.of("skills").text(name),
                    Check.of("skills." + name).nonNegative(Check.of("skills." + name).required(value))));
        }
        levels = Collections.unmodifiableMap(checked);
    }

    /** Checks unspent skill points: a whole number >= 0, or null for none yet. */
    static void checkPoints(Integer points) {
        if (points != null && points < 0) {
            throw new IllegalArgumentException("skillPoints: must be >= 0, got " + points);
        }
    }

    /** The levels with {@code more} added; a skill that isn't among them counts as 0. */
    public Skills plus(Map<String, Double> more) {
        Map<String, Double> sum = new LinkedHashMap<>(levels);
        more.forEach((name, added) -> sum.merge(name, added, Double::sum));
        return new Skills(sum);
    }

    /** The levels, each times {@code factor}. */
    public Map<String, Double> times(double factor) {
        Map<String, Double> multiplied = new LinkedHashMap<>(levels);
        multiplied.replaceAll((_, level) -> factor * level);
        return multiplied;
    }

    /**
     * The levels with each above 0 varied about itself ({@link Draws#vary}, sd {@link Draws#VARIATION},
     * unlogged), one draw each in order; a skill at 0 stays 0 and draws nothing.
     */
    public Map<String, Double> varied(RandomGenerator rng) {
        Draws draws = new Draws(rng);
        Map<String, Double> varied = new LinkedHashMap<>();
        levels.forEach((name, value) ->
                varied.put(name, value > 0 ? draws.vary(value, Draws.VARIATION).value() : value));
        return varied;
    }
}
