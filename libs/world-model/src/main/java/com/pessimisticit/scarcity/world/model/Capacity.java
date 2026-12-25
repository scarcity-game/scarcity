package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.rules.Breakdown;

/**
 * A number of a creature that a {@link TimedEffect} may change (docs/creatures.md, "Timed effects"). A rule that uses
 * one reads it through {@link Entity#changed}. An effect's amount multiplies it, but for {@link #PROTECTION}, which it
 * is added to: armour is often 0.
 */
public enum Capacity {
    /** The hp it regains each second. */
    @JsonProperty("regeneration") REGENERATION(Breakdown.Operation.MULTIPLY),
    /** How hard it is to hit. */
    @JsonProperty("evasion") EVASION(Breakdown.Operation.MULTIPLY),
    /** The damage of its blows and throws, before the target's armour. */
    @JsonProperty("damage") DAMAGE(Breakdown.Operation.MULTIPLY),
    /** How well its blows and throws are aimed. */
    @JsonProperty("accuracy") ACCURACY(Breakdown.Operation.MULTIPLY),
    /** How fast it walks; how far one step may go stays the same. */
    @JsonProperty("speed") SPEED(Breakdown.Operation.MULTIPLY),
    /** How quickly it strikes, bashes and throws: divides the time each takes. */
    @JsonProperty("attack-speed") ATTACK_SPEED(Breakdown.Operation.MULTIPLY),
    /** Its armour against every type of damage. */
    @JsonProperty("protection") PROTECTION(Breakdown.Operation.ADD),
    /** How loud its steps are. */
    @JsonProperty("step-noise") STEP_NOISE(Breakdown.Operation.MULTIPLY),
    /** How faint a noise it hears. */
    @JsonProperty("hearing") HEARING(Breakdown.Operation.MULTIPLY),
    /** How far it sees. */
    @JsonProperty("vision") VISION(Breakdown.Operation.MULTIPLY);

    private final Breakdown.Operation operation;

    Capacity(Breakdown.Operation operation) {
        this.operation = operation;
    }

    /** What an effect's amount does to it. */
    public Breakdown.Operation operation() {
        return operation;
    }
}
