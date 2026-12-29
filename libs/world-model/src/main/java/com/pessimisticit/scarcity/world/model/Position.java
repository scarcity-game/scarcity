package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/** A point in an area: x to the right, y up, origin bottom-left. */
public record Position(
        @JsonProperty(required = true) double x,
        @JsonProperty(required = true) double y) {

    private static final Check X = Check.of("x");
    private static final Check Y = Check.of("y");

    public Position {
        X.finite(x);
        Y.finite(y);
    }

    public double distanceTo(Position other) {
        // Not Math.hypot: its guard against overflow costs several times the square root, and an
        // area's coordinates are nowhere near overflowing when squared.
        double dx = other.x - x;
        double dy = other.y - y;
        return Math.sqrt(dx * dx + dy * dy);
    }

    /**
     * Roughly which way {@code other} is from here: the nearest of eight directions; null when it is this very place.
     */
    public Compass compassTo(Position other) {
        if (x == other.x && y == other.y) {
            return null;
        }
        Compass[] all = Compass.values();
        double eighths = Math.atan2(other.x - x, other.y - y) / (2 * Math.PI) * all.length;
        return all[Math.floorMod(Math.round(eighths), all.length)];
    }

    /**
     * Twice the signed area of this, {@code to} and {@code point}: positive when {@code point} is left of this to
     * {@code to}.
     */
    public double cross(Position to, Position point) {
        return (to.x - x) * (point.y - y) - (to.y - y) * (point.x - x);
    }

    /**
     * The point {@code distance} metres from here toward {@code target}, past it if farther; here when it is this
     * place.
     */
    public Position toward(Position target, double distance) {
        double length = distanceTo(target);
        if (length == 0.0) {
            return this;
        }
        return new Position(x + (target.x - x) * distance / length, y + (target.y - y) * distance / length);
    }

    /** The point {@code distance} metres from here at {@code angle}, in radians from the x axis. */
    public Position toward(double angle, double distance) {
        return new Position(x + distance * Math.cos(angle), y + distance * Math.sin(angle));
    }

    /** The point moved from here {@code times} times by {@code vector}. */
    public Position plus(Vector vector, double times) {
        return new Position(x + times * vector.dx(), y + times * vector.dy());
    }

    public Vector vectorTo(Position other) {
        return new Vector(other.x - x, other.y - y);
    }

    /** The direction of {@code other} from here, in radians from the x axis; 0 when it is this very place. */
    public double angleTo(Position other) {
        return Math.atan2(other.y - y, other.x - x);
    }

    public Position midpoint(Position other) {
        return new Position((x + other.x) / 2, (y + other.y) / 2);
    }
}
