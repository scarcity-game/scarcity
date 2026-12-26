package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.random.RandomGenerator;

/**
 * What an item protects with when worn (docs/items.md, "Armour"): its {@code protection} per damage type, and
 * the {@code coverage}, 0 to 1, of the body it covers (a body piece about 0.6, a cap or boots about 0.1). Worn, it
 * adds {@code protection × coverage} to its wearer's armour.
 */
public record ArmourStats(
        @JsonProperty(required = true) Protection protection,
        @JsonProperty(required = true) double coverage) {

    public ArmourStats {
        Check.of("protection").required(protection);
        Check.of("coverage").probability(coverage);
    }

    /** What it adds to its wearer's armour: {@code protection × coverage}. */
    public Protection worn() {
        return protection.times(coverage);
    }

    /**
     * This with its protection times {@code factor} (an item's {@link Quality}); the coverage is the piece's design.
     */
    public ArmourStats scaled(double factor) {
        return new ArmourStats(protection.times(factor), coverage);
    }

    /** This with its protection varied ({@link Protection#vary}); the coverage is the piece's design. */
    public ArmourStats vary(RandomGenerator rng) {
        return new ArmourStats(protection.vary(rng), coverage);
    }
}
