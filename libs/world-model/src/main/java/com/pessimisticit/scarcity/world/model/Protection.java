package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.random.RandomGenerator;

/**
 * Armour against each {@link DamageType} (docs/items.md, "Armour"): {@code slashing}, {@code piercing} and
 * {@code bludgeoning}, each at least 0. A piece's {@link ArmourStats#protection}, a creature's
 * {@code naturalProtection} (hide, scales, chitin) and its {@code wornProtection} are all this.
 */
public record Protection(
        @JsonProperty(required = true) double slashing,
        @JsonProperty(required = true) double piercing,
        @JsonProperty(required = true) double bludgeoning) {

    /** No armour against anything. */
    public static final Protection NONE = new Protection(0.0, 0.0, 0.0);

    public Protection {
        Check.of("slashing").nonNegative(slashing);
        Check.of("piercing").nonNegative(piercing);
        Check.of("bludgeoning").nonNegative(bludgeoning);
    }

    /** The armour against {@code type}. */
    public double of(DamageType type) {
        return switch (type) {
            case SLASHING -> slashing;
            case PIERCING -> piercing;
            case BLUDGEONING -> bludgeoning;
        };
    }

    /** This and {@code other} together, type by type. */
    public Protection plus(Protection other) {
        return new Protection(slashing + other.slashing, piercing + other.piercing,
                bludgeoning + other.bludgeoning);
    }

    /** Each type's armour times {@code factor}, at least 0. */
    public Protection times(double factor) {
        Check.of("factor").nonNegative(factor);
        return new Protection(slashing * factor, piercing * factor, bludgeoning * factor);
    }

    /**
     * This varied as a generated resource's values are ({@link Draws#vary}, sd {@link Draws#VARIATION} of each,
     * unlogged): one draw for each type above 0, in the order slashing, piercing, bludgeoning; a 0 stays 0 with no
     * draw.
     */
    public Protection vary(RandomGenerator rng) {
        return new Protection(varied(rng, slashing), varied(rng, piercing), varied(rng, bludgeoning));
    }

    private static double varied(RandomGenerator rng, double value) {
        return value > 0.0 ? new Draws(rng).vary(value, Draws.VARIATION).value() : 0.0;
    }
}
