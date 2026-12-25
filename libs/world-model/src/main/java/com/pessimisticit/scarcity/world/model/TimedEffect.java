package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Something that works on a creature for a while (docs/creatures.md, "Timed effects"): until game time {@code until},
 * it changes some of the creature's numbers. It says all it does itself, so no rule asks for its name, which only
 * tells it apart from others: a creature has at most one of a name.
 *
 * @param name what it is called ({@code haste})
 * @param until the game time from which it does nothing any more, removed or not
 * @param changes the amount of each {@link Capacity} it changes, each above 0
 */
public record TimedEffect(
        @JsonProperty(required = true) String name,
        @JsonProperty(required = true) double until,
        @JsonProperty(required = true) Map<Capacity, Double> changes) {

    public TimedEffect {
        Check.text(name, "name");
        Check.finite(until, "until");
        changes = checked(changes);
    }

    /** {@code changes} as an unmodifiable map in {@link Capacity} order, at least one and each amount above 0. */
    public static Map<Capacity, Double> checked(Map<Capacity, Double> changes) {
        if (Check.required(changes, "changes").isEmpty()) {
            throw new IllegalArgumentException("changes: at least one is needed");
        }
        Map<Capacity, Double> checked = new EnumMap<>(changes);
        checked.forEach((capacity, amount) -> Check.positive(Check.required(amount, "changes"), "changes"));
        return Collections.unmodifiableMap(checked);
    }

    /** Whether it still works at {@code time}. */
    public boolean worksAt(double time) {
        return time < until;
    }

    /** {@code value} of {@code capacity} as this changes it. */
    double changed(Capacity capacity, double value) {
        Double amount = changes.get(capacity);
        return amount == null ? value : capacity.operation().apply(value, amount);
    }

    /** This, ending {@code seconds} later. */
    TimedEffect later(double seconds) {
        return new TimedEffect(name, until + seconds, changes);
    }
}
