package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Draw;

/** A damage draw: gaussian {@code mean}, {@code sd}, truncated to [{@code min}, {@code max}). */
public record DamageRoll(
        @JsonProperty(required = true) double mean,
        @JsonProperty(required = true) double sd,
        @JsonProperty(required = true) double min,
        @JsonProperty(required = true) double max) {

    /** The roll about {@code mean}: sd {@link MeleeAttack#DAMAGE_SD} of it, truncated to [0, largest double). */
    public static DamageRoll around(double mean) {
        return new DamageRoll(mean, MeleeAttack.DAMAGE_SD * mean, 0.0, Double.MAX_VALUE);
    }

    public DamageRoll {
        Check.of("mean").finite(mean);
        Check.of("sd").positive(sd);
        new Draw.Truncate(min, max);
    }
}
