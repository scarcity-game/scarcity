package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.EnumMap;
import java.util.Map;

/**
 * An effect of some kind and level before it works on anyone (docs/creatures.md, "Timed effects"): what a potion, and
 * later a spell or an item, gives. It says all it does, so a client can tell before it is used, and nothing looks a
 * kind up by its name.
 *
 * @param name the kind ({@code dodging}), for people and to tell one from another
 * @param level how much of it there is, the "(10)" of dodging (10); absent for a kind that has no levels
 * @param changes the amount of each {@link Capacity} it changes, but for {@code mending}
 * @param mending hp given back each second; absent: none
 * @param supply what uses it up and how much of it there is; absent when nothing does
 * @param span in seconds from when it begins
 */
public record EffectTemplate(
        @JsonProperty(required = true) String name,
        Integer level,
        @JsonProperty(required = true) Map<Capacity, Double> changes,
        Amount mending,
        Supply supply,
        @JsonProperty(required = true) Span span) {

    public EffectTemplate {
        Check.of("name").text(name);
        changes = TimedEffect.checked(changes);
        Check.of("span").required(span);
    }

    /** How much of an effect there is to be used up by {@code use}, on whomever it works. */
    public record Supply(@JsonProperty(required = true) Uses.Use use, @JsonProperty(required = true) Amount amount) {

        public Supply {
            Check.of("use").required(use);
            Check.of("amount").required(amount);
        }
    }

    /** One that only changes numbers for a while. */
    public static EffectTemplate changing(String name, Map<Capacity, Double> changes, Span span) {
        return new EffectTemplate(name, null, changes, null, null, span);
    }

    /** One that gives hp back each second. */
    public static EffectTemplate mending(String name, int level, Amount mending, Span span) {
        return new EffectTemplate(name, level, Map.of(), mending, null, span);
    }

    /** One that is used up. */
    public static EffectTemplate usedUp(String name, int level, Map<Capacity, Double> changes, Supply supply,
            Span span) {
        return new EffectTemplate(name, level, changes, null, supply, span);
    }

    /** What it is on a creature with {@code maxHp} on which it begins at {@code time}. */
    public TimedEffect on(double maxHp, double time) {
        Map<Capacity, Double> amounts = new EnumMap<>(Capacity.class);
        amounts.putAll(changes);
        if (mending != null) {
            amounts.put(Capacity.MENDING, mending.of(maxHp));
        }
        return new TimedEffect(name, level, amounts,
                supply == null ? null : new Uses(supply.use(), supply.amount().of(maxHp)), span.later(time));
    }
}
