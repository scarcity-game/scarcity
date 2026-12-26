package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * A number of a creature that a {@link TimedEffect} may change (docs/creatures.md, "Timed effects"). A rule that uses
 * one reads it through {@link Entity#changed}.
 */
public enum Capacity {
    /** How quickly it does everything it does, walking included; waiting takes as long as ever. */
    @JsonProperty("speed") SPEED(false),
    /** Its strength, for all that strength does. */
    @JsonProperty("strength") STRENGTH(false),
    /** How well its blows and throws are aimed. */
    @JsonProperty("accuracy") ACCURACY(false),
    /** Hp it gets back each second, which no blow holds back. */
    @JsonProperty("mending") MENDING(true),
    /** How loud its steps are. */
    @JsonProperty("step-noise") STEP_NOISE(false),
    /** How faint a noise it hears. */
    @JsonProperty("hearing") HEARING(false),
    /** How far it sees. */
    @JsonProperty("vision") VISION(false);

    private final boolean adds;

    Capacity(boolean adds) {
        this.adds = adds;
    }

    /** Whether amounts are added to the number, all of them; else they multiply it, and only the strongest counts. */
    boolean adds() {
        return adds;
    }

    /** Which of two amounts changes the number more, whether it raises or lowers it. */
    double stronger(double one, double other) {
        if (adds) {
            return Math.max(one, other);
        }
        return Math.abs(Math.log(one)) >= Math.abs(Math.log(other)) ? one : other;
    }
}
