package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * Something that works on a creature for a while (docs/creatures.md, "Timed effects"). It says all it does itself, so
 * no rule asks for its name, which only tells it apart from others: a creature has at most one of a name.
 *
 * @param name the kind ({@code haste})
 * @param level how much of it there was; absent for a kind that has no levels
 * @param changes the amount of each {@link Capacity} it changes, each above 0
 * @param uses what is left of it; absent for one that isn't used up
 * @param span the game times it works between
 */
public record TimedEffect(
        @JsonProperty(required = true) String name,
        Integer level,
        @JsonProperty(required = true) Map<Capacity, Double> changes,
        Uses uses,
        @JsonProperty(required = true) Span span) {

    public TimedEffect {
        Check.of("name").text(name);
        changes = checked(changes);
        Check.of("span").required(span);
    }

    /** {@code changes} as an unmodifiable map in {@link Capacity} order, each amount above 0. */
    static Map<Capacity, Double> checked(Map<Capacity, Double> changes) {
        Map<Capacity, Double> checked = new EnumMap<>(Capacity.class);
        checked.putAll(Check.of("changes").required(changes));
        checked.forEach((_, amount) -> Check.of("changes").positive(Check.of("changes").required(amount)));
        return Collections.unmodifiableMap(checked);
    }

    /** What it changes, and until when. */
    Working working() {
        return new Working("timed-effect", name, changes, Map.of(), span.end());
    }

    /** Whether it still works at {@code time}, removed or not. One that lasts until the creature is whole does. */
    public boolean worksAt(double time) {
        return time < span.end();
    }

    /** Whether it is over at {@code time} on a creature that is whole then. */
    boolean overWhenWhole(double time) {
        return span.until() == null && !span.mustGoOn(time);
    }

    /** How many of {@code use} are left. */
    double left(Uses.Use use) {
        return uses != null && uses.use() == use ? uses.left() : 0.0;
    }

    /** This with {@code amount} of its uses spent at {@code time}; empty when that ends it. */
    Optional<TimedEffect> spent(double amount, double time) {
        double left = uses.left() - amount;
        if (left > 0.0) {
            return Optional.of(new TimedEffect(name, level, changes, new Uses(uses.use(), left), span));
        }
        return span.mustGoOn(time)
                ? Optional.of(new TimedEffect(name, level, changes, null, span.rest()))
                : Optional.empty();
    }

    /** This after a blow at {@code time}, struck or taken. */
    TimedEffect fought(double time) {
        Span renewed = span.renewed(time);
        return renewed.equals(span) ? this : new TimedEffect(name, level, changes, uses, renewed);
    }

    /**
     * This and {@code more} of the same kind, which begins now: the uses of both, and of all else the greater. So the
     * time begins again and isn't added.
     */
    TimedEffect and(TimedEffect more) {
        Map<Capacity, Double> stronger = new EnumMap<>(Capacity.class);
        stronger.putAll(changes);
        more.changes.forEach((capacity, amount) -> stronger.merge(capacity, amount, capacity::stronger));
        Uses both = uses == null || more.uses == null ? more.uses
                : new Uses(more.uses.use(), uses.left() + more.uses.left());
        Integer higher = level == null || more.level == null ? more.level
                : Integer.valueOf(Math.max(level, more.level));
        return new TimedEffect(name, higher, stronger, both, more.span.longer(span));
    }

    /** This, on a clock that is {@code seconds} later. */
    TimedEffect later(double seconds) {
        return new TimedEffect(name, level, changes, uses, span.later(seconds));
    }
}
