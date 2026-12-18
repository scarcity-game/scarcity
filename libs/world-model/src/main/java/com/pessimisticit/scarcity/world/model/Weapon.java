package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.random.RandomGenerator;

/**
 * What a blow is struck with (docs/resources.md, "Weapons"): an item's {@code weapon}, or a creature's
 * {@code naturalWeapon}. All numbers are above 0, in SI units.
 *
 * @param skill the weapon type that trains with use ({@code swords}, {@code daggers}, {@code clubs},
 *     {@code unarmed}, ...)
 * @param damage the hp a blow does before the wielder's strength (libs/combat's {@code MeleeAttack})
 * @param damageTypes how that damage splits by type
 * @param accuracy a factor of the hit odds, about 1
 * @param reach metres, edge to edge, beyond the wielder's own radius
 * @param strikeTime seconds a blow takes
 */
public record Weapon(
        @JsonProperty(required = true) String skill,
        @JsonProperty(required = true) double damage,
        @JsonProperty(required = true) DamageTypes damageTypes,
        @JsonProperty(required = true) double accuracy,
        @JsonProperty(required = true) double reach,
        @JsonProperty(required = true) double strikeTime) {

    public Weapon {
        Check.text(skill, "skill");
        Check.positive(damage, "damage");
        Check.required(damageTypes, "damageTypes");
        Check.positive(accuracy, "accuracy");
        Check.positive(reach, "reach");
        Check.positive(strikeTime, "strikeTime");
    }

    /** This weapon with its damage and accuracy times these factors (an item's {@link Quality}). */
    public Weapon scaled(double damageFactor, double accuracyFactor) {
        return new Weapon(skill, damage * damageFactor, damageTypes, accuracy * accuracyFactor, reach, strikeTime);
    }

    /**
     * This weapon varied as a generated resource's values are ({@link Draws#vary}, sd {@link Draws#VARIATION} of
     * each, unlogged), drawn in the order damage, accuracy, reach, strike time.
     */
    public Weapon vary(RandomGenerator rng) {
        return new Weapon(skill, varied(rng, damage), damageTypes, varied(rng, accuracy), varied(rng, reach),
                varied(rng, strikeTime));
    }

    private static double varied(RandomGenerator rng, double value) {
        return Draws.vary(rng, value, Draws.VARIATION).value();
    }
}
