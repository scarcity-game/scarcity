package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/** A point in an area: x to the right, y up, origin bottom-left. */
public record Position(
        @JsonProperty(required = true) double x,
        @JsonProperty(required = true) double y) {

    public Position {
        Check.finite(x, "x");
        Check.finite(y, "y");
    }

    public double distanceTo(Position other) {
        // Not Math.hypot: its guard against overflow costs several times the square root, and an
        // area's coordinates are nowhere near overflowing when squared.
        double dx = other.x - x;
        double dy = other.y - y;
        return Math.sqrt(dx * dx + dy * dy);
    }
}
