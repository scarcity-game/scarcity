package com.pessimisticit.scarcity.world.model;

import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Random draws from one source that return their own record (docs/action-types.md, "Effect types"). Only a strike's
 * {@code hit} and {@code damage} records are logged (AGENTS.md, "Randomness"); every other caller takes
 * the {@code value} and drops the record, but still draws from the one seeded source.
 */
public final class Draws {

    private static final int MAX_ATTEMPTS = 10_000;

    /** The spread of {@link #vary}: a standard deviation of 5% of the value. */
    public static final double VARIATION = 0.05;

    /** The upper bound of {@link #vary}, as a multiple of the value (finite, so a record is valid JSON). */
    private static final double VARY_CEILING = 2.0;

    private final RandomGenerator rng;

    public Draws(RandomGenerator rng) {
        this.rng = rng;
    }

    /** {@code mean + sd * N(0, 1)}; {@code sd} may be 0. */
    public Draw.Gaussian gaussian(double mean, double sd) {
        Check.of("mean").finite(mean);
        Check.of("sd").nonNegative(sd);
        return new Draw.Gaussian(mean, sd, null, mean + sd * rng.nextGaussian());
    }

    /**
     * A gaussian truncated to {@code [min, max)} by rejection: only the
     * accepted value is drawn into the record.
     */
    public Draw.Gaussian truncatedGaussian(double mean, double sd, double min, double max) {
        Check.of("mean").finite(mean);
        Check.of("sd").positive(sd);
        Draw.Truncate truncate = new Draw.Truncate(min, max);
        for (int i = 0; i < MAX_ATTEMPTS; i++) {
            double value = mean + sd * rng.nextGaussian();
            if (value >= min && value < max) {
                return new Draw.Gaussian(mean, sd, truncate, value);
            }
        }
        throw new IllegalStateException("truncated gaussian: no value in [" + min + ", " + max + ") after "
                + MAX_ATTEMPTS + " draws");
    }

    /**
     * A {@link Draw.SplitGaussian} truncated to {@code [min, max)} by rejection, as {@link #truncatedGaussian} is. Each
     * try draws a uniform for the side, then a gaussian for how far from the mode.
     */
    public Draw.SplitGaussian splitGaussian(double mode, double left, double right, Draw.Truncate truncate) {
        Check.of("mode").finite(mode);
        Check.of("left").positive(left);
        Check.of("right").positive(right);
        for (int i = 0; i < MAX_ATTEMPTS; i++) {
            boolean below = rng.nextDouble() * (left + right) < left;
            double away = Math.abs(rng.nextGaussian());
            double value = below ? mode - left * away : mode + right * away;
            if (value >= truncate.min() && value < truncate.max()) {
                return new Draw.SplitGaussian(mode, left, right, truncate, value);
            }
        }
        throw new IllegalStateException("split gaussian: no value in [" + truncate.min() + ", " + truncate.max()
                + ") after " + MAX_ATTEMPTS + " draws");
    }

    /**
     * A positive quantity varied about {@code value}: a gaussian with mean {@code value} and sd
     * {@code fraction * value} (use {@link #VARIATION}), truncated to
     * {@code [Double.MIN_VALUE, 2 * value)}. The lower bound is the smallest positive double, so the
     * result is never zero or negative (rejection redraws it, as in {@link #truncatedGaussian}). The upper
     * bound is finite so the record is valid JSON (no {@code Infinity}); at {@code fraction} 0.05 it is
     * 20 sd away, so it only matters for a large {@code fraction}.
     */
    public Draw.Gaussian vary(double value, double fraction) {
        Check.of("value").positive(value);
        Check.of("fraction").positive(fraction);
        return truncatedGaussian(value, fraction * value, Double.MIN_VALUE, VARY_CEILING * value);
    }

    /** True when {@code uniformValue < probability}, {@code uniformValue} uniform in [0, 1). */
    public Draw.Bernoulli bernoulli(double probability) {
        Check.of("p").probability(probability);
        double uniformValue = rng.nextDouble();
        return new Draw.Bernoulli(probability, uniformValue, uniformValue < probability);
    }

    /** A value uniform in {@code [min, max)}. */
    public Draw.Uniform uniform(double min, double max) {
        Check.of("min").finite(min);
        Check.of("max").finite(max);
        return new Draw.Uniform(min, max, min + (max - min) * rng.nextDouble());
    }

    /** Picks an index with probability weight / sum; the weights must be positive and finite. */
    public Draw.Categorical categorical(List<Double> weights) {
        if (weights.isEmpty()) {
            throw new IllegalArgumentException("weights: at least one is needed");
        }
        weights.forEach(weight -> Check.of("weights").positive(weight));
        double uniformValue = rng.nextDouble();
        return new Draw.Categorical(weights, uniformValue, pick(weights, uniformValue));
    }

    /**
     * The first index whose cumulative weight divided by the sum is greater
     * than {@code uniformValue}. Assumes positive finite weights and {@code uniformValue} in [0, 1).
     */
    public static int pick(List<Double> weights, double uniformValue) {
        double total = 0.0;
        for (double w : weights) {
            total += w;
        }
        double cumulative = 0.0;
        for (int i = 0; i < weights.size(); i++) {
            cumulative += weights.get(i);
            if (cumulative / total > uniformValue) {
                return i;
            }
        }
        return weights.size() - 1;
    }
}
