package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Collections;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.random.RandomGenerator;

/**
 * What a blow is struck with (docs/items.md, "Weapons"): an item's {@code weapon}, or a creature's
 * {@code naturalWeapon}. All numbers are above 0, in SI units.
 *
 * @param skill the weapon type that trains with use ({@code swords}, {@code daggers}, {@code clubs},
 *     {@code unarmed}, ...)
 * @param damage the hp a blow does before the wielder's strength (libs/combat's {@code MeleeAttack})
 * @param damageTypes how that damage splits by type
 * @param accuracy a factor of the hit odds, about 1
 * @param reach metres, edge to edge, beyond the wielder's own radius
 * @param strikeTime seconds a blow takes
 * @param finesse the share of what its wielder's attributes add that is dexterity's, 0 to 1, the rest strength's; null
 *     for 0, all of it strength's, as a natural weapon's is
 * @param procs the chance of each of its procs on a hit, by the proc's name ({@code rules.Proc}); empty, and absent in
 *     JSON, for none
 */
public record WeaponStats(
        @JsonProperty(required = true) String skill,
        @JsonProperty(required = true) double damage,
        @JsonProperty(required = true) DamageTypes damageTypes,
        @JsonProperty(required = true) double accuracy,
        @JsonProperty(required = true) double reach,
        @JsonProperty(required = true) double strikeTime,
        @JsonInclude(JsonInclude.Include.NON_NULL) Double finesse,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) SortedMap<String, Double> procs) {

    public WeaponStats {
        Check.of("skill").text(skill);
        Check.of("damage").positive(damage);
        Check.of("damageTypes").required(damageTypes);
        Check.of("accuracy").positive(accuracy);
        Check.of("reach").positive(reach);
        Check.of("strikeTime").positive(strikeTime);
        if (finesse != null) {
            Check.of("finesse").probability(finesse);
            finesse = finesse == 0.0 ? null : finesse;
        }
        if (procs == null || procs.isEmpty()) {
            procs = Collections.emptySortedMap();
        } else {
            procs.forEach((name, chance) -> Check.of("procs." + name).probability(chance));
            procs = Collections.unmodifiableSortedMap(new TreeMap<>(procs));
        }
    }

    /** This weapon with these procs instead of its own. */
    public WeaponStats withProcs(Map<String, Double> newProcs) {
        return new WeaponStats(skill, damage, damageTypes, accuracy, reach, strikeTime, finesse,
                new TreeMap<>(newProcs));
    }

    /** The one number {@code attributes} drive it with: dexterity by its {@link #finesse}, strength by the rest. */
    public double power(Attributes attributes) {
        return strengthOf(attributes) + dexterityOf(attributes);
    }

    /** The strength in {@link #power}. */
    public double strengthOf(Attributes attributes) {
        return finesse == null ? attributes.strength() : attributes.strength() * (1 - finesse);
    }

    /** The dexterity in {@link #power}. */
    public double dexterityOf(Attributes attributes) {
        return finesse == null ? 0.0 : attributes.dexterity() * finesse;
    }

    /** This weapon with its damage and accuracy times these factors (an item's {@link Quality}). */
    public WeaponStats scaled(double damageFactor, double accuracyFactor) {
        return new WeaponStats(skill, damage * damageFactor, damageTypes, accuracy * accuracyFactor, reach, strikeTime,
                finesse, procs);
    }

    /** This weapon with its reach and strike time times these factors (a mob's build). */
    public WeaponStats sized(double reachFactor, double timeFactor) {
        return new WeaponStats(skill, damage, damageTypes, accuracy, reach * reachFactor, strikeTime * timeFactor,
                finesse, procs);
    }

    /**
     * This weapon varied as a generated resource's values are ({@link Draws#vary}, sd {@link Draws#VARIATION} of
     * each, unlogged), drawn in the order damage, accuracy, reach, strike time. Its procs stay.
     */
    public WeaponStats vary(RandomGenerator rng) {
        return new WeaponStats(skill, varied(rng, damage), damageTypes, varied(rng, accuracy), varied(rng, reach),
                varied(rng, strikeTime), finesse, procs);
    }

    private static double varied(RandomGenerator rng, double value) {
        return new Draws(rng).vary(value, Draws.VARIATION).value();
    }
}
