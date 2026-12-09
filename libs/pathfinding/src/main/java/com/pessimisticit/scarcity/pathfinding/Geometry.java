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

    /** The distance from {@code point} to the segment {@code from to}. */
    static double segmentDistance(Position from, Position to, Position point) {
        double dx = to.x() - from.x();
        double dy = to.y() - from.y();
        double length2 = dx * dx + dy * dy;
        double fraction = length2 == 0.0 ? 0.0
                : Math.clamp(((point.x() - from.x()) * dx + (point.y() - from.y()) * dy) / length2, 0.0, 1.0);
        return Math.hypot(from.x() + fraction * dx - point.x(), from.y() + fraction * dy - point.y());
    }

    /** The point {@code distance} metres from {@code from} toward {@code to}. */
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
