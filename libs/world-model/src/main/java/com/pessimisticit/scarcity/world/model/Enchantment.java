package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;

/**
 * What an enchanted item does for whoever wears or wields it (docs/items.md, "Enchantments"), for as long as it does.
 * Like an {@link EffectTemplate} it says all of it, so no rule looks a kind up by its name, and it is the item's
 * design: nothing of it changes. What is used up is kept by the wearer ({@link WornEnchantment}).
 *
 * @param name the kind ({@code cleaving})
 * @param level how much of it there is, the "(3)" of cleaving (3)
 * @param changes the amount of each {@link Capacity} it changes, but for {@code mending}
 * @param skills the levels it adds to each skill, discovered or not
 * @param mending hp given back each second; absent: none
 * @param charges what uses it up, and how it comes back; absent when nothing does
 */
public record Enchantment(
        @JsonProperty(required = true) String name,
        @JsonProperty(required = true) int level,
        @JsonProperty(required = true) Map<Capacity, Double> changes,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<String, Double> skills,
        Amount mending,
        Charges charges) {

    public Enchantment {
        Check.of("name").text(name);
        Check.of("level").positive(level);
        changes = TimedEffect.checked(changes);
        skills = new Skills(skills).levels();
    }

    /**
     * What an enchantment is used up by and comes back from.
     *
     * @param amount how much there is of it when it is full
     * @param refill the seconds in which it fills up from nothing, evenly
     */
    public record Charges(
            @JsonProperty(required = true) Uses.Use use,
            @JsonProperty(required = true) Amount amount,
            @JsonProperty(required = true) double refill) {

        public Charges {
            Check.of("use").required(use);
            Check.of("amount").required(amount);
            Check.of("refill").positive(refill);
        }
    }

    /** One that changes numbers. */
    public static Enchantment changing(String name, int level, Map<Capacity, Double> changes) {
        return new Enchantment(name, level, changes, null, null, null);
    }

    /** One that adds {@code levels} to {@code skill}. */
    public static Enchantment teaching(String name, int level, String skill, double levels) {
        return new Enchantment(name, level, Map.of(), Map.of(skill, levels), null, null);
    }

    /** One that gives hp back each second. */
    public static Enchantment mending(String name, int level, Amount mending) {
        return new Enchantment(name, level, Map.of(), null, mending, null);
    }

    /** One that is used up and comes back. */
    public static Enchantment charged(String name, int level, Charges charges) {
        return new Enchantment(name, level, Map.of(), null, null, charges);
    }

    /** What an item's name says of it: {@code stone shell (2)}. */
    public String title() {
        return name.replace('-', ' ') + " (" + level + ")";
    }
}
