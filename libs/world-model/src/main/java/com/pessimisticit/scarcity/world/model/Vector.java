package com.pessimisticit.scarcity.world.model;

/** A direction or an offset in an area, or a velocity: ({@code dx}, {@code dy}) metres, or metres per second. */
public record Vector(double dx, double dy) {

    public static final Vector ZERO = new Vector(0.0, 0.0);

    /** One metre at {@code angle}, in radians from the x axis. */
    public static Vector unit(double angle) {
        return new Vector(Math.cos(angle), Math.sin(angle));
    }

    public Vector plus(Vector other) {
        return new Vector(dx + other.dx, dy + other.dy);
    }

    public Vector minus(Vector other) {
        return new Vector(dx - other.dx, dy - other.dy);
    }

    public Vector times(double factor) {
        return new Vector(factor * dx, factor * dy);
    }

    public Vector over(double divisor) {
        return new Vector(dx / divisor, dy / divisor);
    }

    public double dot(Vector other) {
        return dx * other.dx + dy * other.dy;
    }

    public double length() {
        return Math.hypot(dx, dy);
    }

    public boolean isZero() {
        return dx == 0.0 && dy == 0.0;
    }
}
