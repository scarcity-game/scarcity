package com.pessimisticit.scarcity.world.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.random.RandomGenerator;

/** The rules of an entity's {@code skills} map (docs/resources.md, "Skills"): what it may hold and how a mob's are varied. */
public final class Skills {

    private Skills() {
    }

    /** {@code found} (null: none) as an unmodifiable map in its order, each level a number >= 0 under a non-blank name. */
    static Map<String, Double> checked(Map<String, Double> found) {
        Map<String, Double> checked = new LinkedHashMap<>();
        if (found != null) {
            found.forEach((name, value) -> checked.put(Check.text(name, "skills"),
                    Check.nonNegative(Check.required(value, "skills." + name), "skills." + name)));
        }
        return Collections.unmodifiableMap(checked);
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
