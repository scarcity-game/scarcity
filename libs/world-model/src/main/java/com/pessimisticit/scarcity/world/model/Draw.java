package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.util.List;

/**
 * A random draw with everything needed to check it (docs/action-types.md,
 * "Behaviours" and "Effect types"). The JSON {@code dist} selects the record.
 * The log's {@code "for"} key is not part of the draw; the log adds it.
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "dist")
@JsonSubTypes({
    @JsonSubTypes.Type(value = Draw.Categorical.class, name = "categorical"),
    @JsonSubTypes.Type(value = Draw.Gaussian.class, name = "gaussian"),
    @JsonSubTypes.Type(value = Draw.SplitGaussian.class, name = "split-gaussian"),
    @JsonSubTypes.Type(value = Draw.Bernoulli.class, name = "bernoulli"),
    @JsonSubTypes.Type(value = Draw.Uniform.class, name = "uniform")
})
public sealed interface Draw permits Draw.Categorical, Draw.Gaussian, Draw.SplitGaussian, Draw.Bernoulli,
        Draw.Uniform {

    /** {@code value}: the index of the first weight whose cumulative share is greater than {@code u}. */
    record Categorical(
            @JsonProperty(required = true) List<Double> weights,
            @JsonProperty(required = true) double u,
            @JsonProperty(required = true) int value) implements Draw {
        public Categorical {
            weights = List.copyOf(Check.of("weights").required(weights));
            weights.forEach(weight -> Check.of("weights").finite(weight));
            Check.of("u").finite(u);
        }
    }

    /** A gaussian value; with {@code truncate}, only the accepted value is recorded. */
    record Gaussian(
            @JsonProperty(required = true) double mean,
            @JsonProperty(required = true) double sd,
            Truncate truncate,
            @JsonProperty(required = true) double value) implements Draw {
        public Gaussian {
            Check.of("mean").finite(mean);
            Check.of("sd").nonNegative(sd);
            Check.of("value").finite(value);
        }
    }

    /**
     * A split (two-piece) gaussian: below its {@code mode} the half of a gaussian of sd {@code left}, above it that of
     * one of sd {@code right}, joined at the same height, so that {@code left / (left + right)} of it is below. Without
     * {@code truncate} its mean is {@link #mean}.
     */
    record SplitGaussian(
            @JsonProperty(required = true) double mode,
            @JsonProperty(required = true) double left,
            @JsonProperty(required = true) double right,
            Truncate truncate,
            @JsonProperty(required = true) double value) implements Draw {

        /** The mean distance from the mode of the half of a gaussian of sd 1. */
        public static final double HALF_MEAN = Math.sqrt(2 / Math.PI);

        public SplitGaussian {
            Check.of("mode").finite(mode);
            Check.of("left").positive(left);
            Check.of("right").positive(right);
            Check.of("value").finite(value);
        }

        /** The mean of one that isn't truncated. */
        public static double mean(double mode, double left, double right) {
            return mode + HALF_MEAN * (right - left);
        }
    }

    /** True when {@code u < p}. */
    record Bernoulli(
            @JsonProperty(required = true) double p,
            @JsonProperty(required = true) double u,
            @JsonProperty(required = true) boolean value) implements Draw {
        public Bernoulli {
            Check.of("p").finite(p);
            Check.of("u").finite(u);
        }
    }

    /** A value uniform in {@code [min, max)}. */
    record Uniform(
            @JsonProperty(required = true) double min,
            @JsonProperty(required = true) double max,
            @JsonProperty(required = true) double value) implements Draw {
        public Uniform {
            Check.of("min").finite(min);
            Check.of("max").finite(max);
            Check.of("value").finite(value);
            if (max <= min) {
                throw new IllegalArgumentException("max: must be > min (" + min + "), got " + max);
            }
        }
    }

    /** Bounds of a truncated gaussian: {@code min} inclusive, {@code max} exclusive. */
    record Truncate(
            @JsonProperty(required = true) double min,
            @JsonProperty(required = true) double max) {
        public Truncate {
            Check.of("min").finite(min);
            Check.of("max").finite(max);
            if (max <= min) {
                throw new IllegalArgumentException("max: must be > min (" + min + "), got " + max);
            }
        }
    }
}
