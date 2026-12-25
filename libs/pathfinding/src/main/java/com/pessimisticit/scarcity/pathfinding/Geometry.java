package com.pessimisticit.scarcity.pathfinding;

import com.pessimisticit.scarcity.world.model.Position;

/** Plane geometry for paths: x to the right, y up, so counter-clockwise is a left turn. */
final class Geometry {

    private Geometry() {
    }

    /** Twice the signed area of {@code from to point}: positive when {@code point} is left of the line from {@code from} to {@code to}. */
    static double cross(Position from, Position to, Position point) {
        return (to.x() - from.x()) * (point.y() - from.y()) - (to.y() - from.y()) * (point.x() - from.x());
    }

    /** The point of the segment {@code from to} nearest {@code point}. */
    static Position nearestOn(Position from, Position to, Position point) {
        double dx = to.x() - from.x();
        double dy = to.y() - from.y();
        double fraction = fraction(from, dx, dy, point);
        return new Position(from.x() + fraction * dx, from.y() + fraction * dy);
    }

    /** The distance from {@code point} to the segment {@code from to}. */
    static double segmentDistance(Position from, Position to, Position point) {
        double dx = to.x() - from.x();
        double dy = to.y() - from.y();
        double fraction = fraction(from, dx, dy, point);
        return Math.hypot(from.x() + fraction * dx - point.x(), from.y() + fraction * dy - point.y());
    }

    /** How far along the segment from {@code from} by ({@code dx}, {@code dy}) its point nearest {@code point} is, 0 to 1. */
    private static double fraction(Position from, double dx, double dy, Position point) {
        double length2 = dx * dx + dy * dy;
        return length2 == 0.0 ? 0.0
                : Math.clamp(((point.x() - from.x()) * dx + (point.y() - from.y()) * dy) / length2, 0.0, 1.0);
    }

    /** The point {@code time} metres from {@code from} toward {@code to}. */
    static Position toward(Position from, Position to, double distance) {
        double length = from.distanceTo(to);
        if (length == 0.0) {
            return from;
        }
        return new Position(from.x() + (to.x() - from.x()) * distance / length, from.y() + (to.y() - from.y()) * distance / length);
    }

    static Position midpoint(Position from, Position to) {
        return new Position((from.x() + to.x()) / 2, (from.y() + to.y()) / 2);
    }
}
