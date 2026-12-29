package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Where a hurt creature is in regaining its hp (docs/creatures.md, "Regeneration"): its {@code hp} is as of game time
 * {@code at}. One stored before #1682 has a {@code suppression} too, which is dropped.
 */
@JsonIgnoreProperties("suppression")
public record Healing(@JsonProperty(required = true) double at) {

    public Healing {
        Check.of("at").finite(at);
    }

    /** The same healing as of {@code time}; itself when {@code time} is not later. */
    public Healing asOf(double time) {
        return time <= at ? this : new Healing(time);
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
