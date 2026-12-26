package com.pessimisticit.scarcity.world.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.random.RandomGenerator;

/** The rules of an entity's {@code skills} map (docs/creatures.md, "Skills"): what it may hold and how a mob's are varied. */
public final class Skills {

    private Skills() {
    }

    /** {@code found} (null: none) as an unmodifiable map in its order, each level a number >= 0 under a non-blank name. */
    static Map<String, Double> checked(Map<String, Double> found) {
        Map<String, Double> checked = new LinkedHashMap<>();
        if (found != null) {
            found.forEach((name, value) -> checked.put(Check.of("skills").text(name),
                    Check.of("skills." + name).nonNegative(Check.of("skills." + name).required(value))));
        }
        return Collections.unmodifiableMap(checked);
    }

    /** Checks unspent skill points: a whole number >= 0, or null for none yet. */
    static void checkPoints(Integer points) {
        if (points != null && points < 0) {
            throw new IllegalArgumentException("skillPoints: must be >= 0, got " + points);
        }
    }

    /** {@code found} (null: none) as an unmodifiable map in its order, each aptitude a number > 0 under a non-blank name. */
    static Map<String, Double> checkedAptitudes(Map<String, Double> found) {
        Map<String, Double> checked = new LinkedHashMap<>();
        if (found != null) {
            found.forEach((name, value) -> checked.put(Check.of("aptitudes").text(name),
                    Check.of("aptitudes." + name).positive(Check.of("aptitudes." + name).required(value))));
        }
        return Collections.unmodifiableMap(checked);
    }

    /**
     * The aptitudes of a character of a class with {@code classAptitudes} and a race with {@code raceModifiers}: for
     * each skill either names, the class's (1.0 if absent) times the race's (1.0 if absent); class skills first, in
     * order, then the race's others.
     */
    public static Map<String, Double> combinedAptitudes(Map<String, Double> classAptitudes,
            Map<String, Double> raceModifiers) {
        Map<String, Double> combined = new LinkedHashMap<>(classAptitudes);
        raceModifiers.forEach((name, modifier) ->
                combined.merge(name, modifier, (fromClass, fromRace) -> fromClass * fromRace));
        return combined;
    }

    /**
     * {@code skills} with each level above 0 varied about itself ({@link Draws#vary}, sd {@link Draws#VARIATION},
     * unlogged), one draw each in order; a skill at 0 stays 0 and draws nothing.
     */
    public static Map<String, Double> varied(Map<String, Double> skills, RandomGenerator rng) {
        Map<String, Double> varied = new LinkedHashMap<>();
        skills.forEach((name, value) ->
                varied.put(name, value > 0 ? Draws.vary(rng, value, Draws.VARIATION).value() : value));
        return varied;
    }
}
