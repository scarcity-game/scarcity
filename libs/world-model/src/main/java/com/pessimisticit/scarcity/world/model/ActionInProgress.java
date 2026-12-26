package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import tools.jackson.databind.node.ObjectNode;

/**
 * An entity's {@code action}: what it is doing now (docs/actions.md,
 * "Actions"). {@code seq}, optional, is the log entry of its start.
 */
public record ActionInProgress(
        @JsonProperty(required = true) String type,
        @JsonProperty(required = true) ObjectNode params,
        @JsonProperty(required = true) double start,
        @JsonProperty(required = true) double end,
        @JsonProperty(required = true) Timing timing,
        Long seq) {

    /**
     * The duration of an action that never ends by itself: far past any game time, but a finite number, which JSON and
     * every reader take.
     */
    public static final double FOREVER = 1.0e12;

    public ActionInProgress {
        Check.of("type").text(type);
        params = Check.of("params").required(params).deepCopy();
        Check.of("start").finite(start);
        Check.of("end").finite(end);
        if (end < start) {
            throw new IllegalArgumentException("end: must not be before start (" + start + "), got " + end);
        }
        Check.of("timing").required(timing);
        if (seq != null && seq < 0) {
            throw new IllegalArgumentException("seq: must be >= 0, got " + seq);
        }
    }

    /**
     * Replaces the generated accessor of the {@code params} component so that
     * it returns a copy: an {@code ObjectNode} is mutable, and the record must
     * stay immutable.
     */
    public ObjectNode params() {
        return params.deepCopy();
    }

    /** This action ending at {@code time} instead: a channel that was stopped (docs/actions.md, "Actions"). */
    public ActionInProgress endingAt(double time) {
        return new ActionInProgress(type, params, start, time, timing, seq);
    }

    /**
     * Whether it never ends by itself: its entity is dormant until something interrupts it (docs/actions.md, "Dormant
     * mobs").
     */
    public boolean dormant() {
        return end >= FOREVER;
    }

    public double duration() {
        return end - start;
    }
}
