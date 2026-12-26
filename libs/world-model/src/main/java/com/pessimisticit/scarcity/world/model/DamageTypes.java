package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * How a blow's damage splits by type (docs/items.md, "Weapons"): the shares {@code slashing}, {@code piercing}
 * and {@code bludgeoning}, each at least 0 and summing to 1. Armour mitigates by type ({@link Protection}).
 */
public record DamageTypes(
        @JsonProperty(required = true) double slashing,
        @JsonProperty(required = true) double piercing,
        @JsonProperty(required = true) double bludgeoning) {

    /** How far from 1 the shares' sum may be, for rounding. */
    private static final double SUM_TOLERANCE = 1e-9;

    /** All of it slashing: claws, an edge. */
    public static final DamageTypes SLASHING = new DamageTypes(1.0, 0.0, 0.0);

    /** All of it piercing: a bite, a sting, a point. */
    public static final DamageTypes PIERCING = new DamageTypes(0.0, 1.0, 0.0);

    /** All of it bludgeoning: fists, hooves, slams, a thrown stone. */
    public static final DamageTypes BLUDGEONING = new DamageTypes(0.0, 0.0, 1.0);

    /** The share of the blow that is {@code type}. */
    public double of(DamageType type) {
        return switch (type) {
            case SLASHING -> slashing;
            case PIERCING -> piercing;
            case BLUDGEONING -> bludgeoning;
        };
    }

    public DamageTypes {
        Check.of("slashing").nonNegative(slashing);
        Check.of("piercing").nonNegative(piercing);
        Check.of("bludgeoning").nonNegative(bludgeoning);
        if (Math.abs(slashing + piercing + bludgeoning - 1.0) > SUM_TOLERANCE) {
            throw new IllegalArgumentException("damageTypes: slashing + piercing + bludgeoning must be 1, got "
                    + (slashing + piercing + bludgeoning));
        }
    }
}
