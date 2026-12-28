package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Where a hurt creature is in regaining its hp (docs/creatures.md, "Regeneration"): its {@code hp} is as of game time
 * {@code at}, when a share {@code suppression} (0 to 1) of its regeneration was held back by the last blow. The
 * suppression fades as {@code e^(-t / FADE)}, so what it regains over any time is exact, however the time is split.
 */
public record Healing(@JsonProperty(required = true) double at, @JsonProperty(required = true) double suppression) {

    /** The game seconds in which the suppression of a blow falls to {@code 1 / e}, about 37%. */
    public static final double FADE = 20.0;

    public Healing {
        Check.of("at").finite(at);
        Check.of("suppression").probability(suppression);
    }

    /** From a blow at {@code time}: suppressed but for the share {@code kept}. */
    public static Healing struck(double time, double kept) {
        return new Healing(time, 1.0 - kept);
    }

    /**
     * How many seconds of unsuppressed regeneration it had from {@code at} to {@code time}: with {@code t} between
     * them, {@code t - suppression * FADE * (1 - e^(-t / FADE))}; 0 when {@code time} is not later.
     */
    public double seconds(double time) {
        double elapsed = Math.max(0.0, time - at);
        return elapsed + suppression * FADE * Math.expm1(-elapsed / FADE);
    }

    /** The share of its regeneration it has at {@code at}: what the blow doesn't hold back then. */
    public double share() {
        return 1.0 - suppression;
    }

    /**
     * The seconds from {@code at} until no more than {@code share} (above 0) is held back; 0 when that is so already.
     */
    public double secondsUntilHeldBack(double share) {
        return suppression <= share ? 0.0 : FADE * Math.log(suppression / share);
    }

    /** The same healing as of {@code time}, its suppression faded; itself when {@code time} is not later. */
    public Healing asOf(double time) {
        return time <= at ? this : new Healing(time, suppression * Math.exp(-(time - at) / FADE));
    }

    /** Whether something is whole some seconds from when its healing is as of. */
    @FunctionalInterface
    interface Wholeness {
        boolean after(double seconds);
    }

    /**
     * The least number of seconds after which {@code whole} holds, as it does from some time on.
     *
     * @param about a guess, above 0
     */
    static double least(double about, Wholeness whole) {
        double early = 0.0;
        double late = about;
        while (!whole.after(late)) {
            late *= 2;
        }
        double middle = late / 2;
        while (early < middle && middle < late) {
            if (whole.after(middle)) {
                late = middle;
            } else {
                early = middle;
            }
            middle = (early + late) / 2;
        }
        return late;
    }
}
