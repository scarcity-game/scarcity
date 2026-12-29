package com.pessimisticit.scarcity.world.model;

/**
 * The argument checks of one key, for the constructors of the model and of the rules
 * ({@code model.rules}): {@code Check.of("speed").positive(speed)}. Every message starts with the
 * key, so a bad document says which key is wrong.
 */
public final class Check {

    private final String key;

    private Check(String key) {
        this.key = key;
    }

    /** The checks of the value under {@code key}. */
    public static Check of(String key) {
        return new Check(key);
    }

    public <T> T required(T value) {
        if (value == null) {
            throw new IllegalArgumentException(key + ": required");
        }
        return value;
    }

    public String text(String value) {
        if (required(value).isBlank()) {
            throw new IllegalArgumentException(key + ": must not be blank");
        }
        return value;
    }

    public String optionalText(String value) {
        return value == null ? null : text(value);
    }

    public double finite(double value) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(key + ": must be a finite number, got " + value);
        }
        return value;
    }

    public double positive(double value) {
        if (finite(value) <= 0.0) {
            throw new IllegalArgumentException(key + ": must be > 0, got " + value);
        }
        return value;
    }

    public double nonNegative(double value) {
        if (finite(value) < 0.0) {
            throw new IllegalArgumentException(key + ": must be >= 0, got " + value);
        }
        return value;
    }

    public double probability(double value) {
        if (!(value >= 0.0 && value <= 1.0)) {
            throw new IllegalArgumentException(key + ": must be in [0, 1], got " + value);
        }
        return value;
    }

    public Double optionalPositive(Double value) {
        return value == null ? null : positive(value);
    }

    public Double optionalFinite(Double value) {
        return value == null ? null : Double.valueOf(finite(value));
    }

    public Double optionalNonNegative(Double value) {
        return value == null ? null : nonNegative(value);
    }
}
