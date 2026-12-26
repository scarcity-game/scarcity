package com.pessimisticit.scarcity.world.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A creature's {@code aptitudes} map (docs/creatures.md, "Skills"): unmodifiable, in the order given, each aptitude a
 * number > 0 under a non-blank name.
 *
 * @param bySkill null reads as none
 */
public record Aptitudes(Map<String, Double> bySkill) {

    public Aptitudes {
        Map<String, Double> checked = new LinkedHashMap<>();
        if (bySkill != null) {
            bySkill.forEach((name, value) -> checked.put(Check.of("aptitudes").text(name),
                    Check.of("aptitudes." + name).positive(Check.of("aptitudes." + name).required(value))));
        }
        bySkill = Collections.unmodifiableMap(checked);
    }

    /**
     * The aptitudes of a character of a class with these and a race with {@code raceModifiers}: for each skill either
     * names, the class's (1.0 if absent) times the race's (1.0 if absent); class skills first, in order, then the
     * race's others.
     */
    public Map<String, Double> times(Map<String, Double> raceModifiers) {
        Map<String, Double> combined = new LinkedHashMap<>(bySkill);
        raceModifiers.forEach((name, modifier) ->
                combined.merge(name, modifier, (fromClass, fromRace) -> fromClass * fromRace));
        return combined;
    }
}
