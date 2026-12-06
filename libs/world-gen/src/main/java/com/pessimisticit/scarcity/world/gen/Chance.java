package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Every random choice a generator makes, drawn from one source in order (AGENTS.md, "Randomness"), so a
 * seed makes the same level again. The draws are not logged.
 */
public final class Chance {

    private final RandomGenerator rng;

    public Chance(RandomGenerator rng) {
        this.rng = rng;
    }

    /** A value uniform in [{@code min}, {@code max}). */
    public double uniform(double min, double max) {
        return Draws.uniform(rng, min, max).value();
    }

    /** A gaussian of {@code mean} and {@code sd}, truncated to [{@code min}, {@code max}) by rejection. */
    public double truncatedGaussian(double mean, double sd, double min, double max) {
        return Draws.truncatedGaussian(rng, mean, sd, min, max).value();
    }

    /** One of {@code n} options: a uniform draw over [0, n), floored. */
    public int index(int n) {
        if (n < 1) {
            throw new IllegalArgumentException("nothing to choose from");
        }
        return Math.min(n - 1, (int) Math.floor(uniform(0.0, n)));
    }

    /** One of {@code weights.size()} options, each as likely as its weight: a categorical draw. */
    public int categorical(List<Double> weights) {
        return Draws.categorical(rng, weights).value();
    }

    public boolean bernoulli(double p) {
        return Draws.bernoulli(rng, p).value();
    }

    /**
     * A fresh cell id from the same source. A level draws them after all its choices, so a seed's choices are
     * the same with or without them.
     */
    public String newCellId() {
        return Ids.newId(ResourceKind.CELL, rng);
    }
}
