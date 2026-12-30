package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Draw;

/**
 * A damage draw: a {@link Draw.SplitGaussian} about {@code mode}, with the sd {@code left} below it and {@code right}
 * above it, truncated to [{@code min}, {@code max}).
 */
public record DamageRoll(
        @JsonProperty(required = true) double mode,
        @JsonProperty(required = true) double left,
        @JsonProperty(required = true) double right,
        @JsonProperty(required = true) double min,
        @JsonProperty(required = true) double max) {

    public DamageRoll {
        Check.of("mode").finite(mode);
        Check.of("left").positive(left);
        Check.of("right").positive(right);
        new Draw.Truncate(min, max);
    }

    /** The roll of a hit of {@code force}, times {@code factor}, truncated to [0, largest double). */
    static DamageRoll of(MeleeAttack.Force force, double factor) {
        double mode = force.mode() * factor;
        return new DamageRoll(mode, force.left() * mode, force.right() * mode, 0.0, Double.MAX_VALUE);
    }

    /**
     * The mean of a roll {@link #of} a force. Its truncation takes nothing from it that a double could hold: 0 is at
     * least 10 sd below the mode, as {@code left} is never above {@link MeleeAttack#DAMAGE_SD} of it.
     */
    double mean() {
        return Draw.SplitGaussian.mean(mode, left, right);
    }
}
