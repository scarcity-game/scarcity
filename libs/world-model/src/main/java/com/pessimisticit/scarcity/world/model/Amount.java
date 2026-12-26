package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * An amount that suits the small and the big: {@code flat}, or {@code share} of a creature's max hp, whichever is more.
 * Neither is below 0, and one is above it.
 */
public record Amount(@JsonProperty(required = true) double flat, @JsonProperty(required = true) double share) {

    public Amount {
        Check.of("flat").nonNegative(flat);
        Check.of("share").nonNegative(share);
        Check.of("flat or share").positive(flat + share);
    }

    /** So much, whoever it is for. */
    public static Amount flat(double flat) {
        return new Amount(flat, 0.0);
    }

    /** {@code share} of max hp. */
    public static Amount share(double share) {
        return new Amount(0.0, share);
    }

    /** What it comes to for one with {@code maxHp}. */
    public double of(double maxHp) {
        return Math.max(flat, share * maxHp);
    }
}
