package com.pessimisticit.scarcity.world.model;

/**
 * The one diminishing-returns curve of the rules (#238, "Combat model v2"): {@code soft(x, k) = ln(1 + x / k)}. It is
 * 0 at 0, about {@code x / k} while {@code x} is small next to {@code k}, and keeps growing ever more slowly, with no
 * cap. Each use names its own {@code k}: the {@code x} at which it gives {@code ln 2}, about 0.69.
 *
 * @param k the curve's scale, {@code > 0}
 */
public record Soft(double k) {

    /** {@code ln(1 + x / k)}, for {@code x ≥ 0}. */
    public double of(double x) {
        return Math.log1p(x / k);
    }
}
