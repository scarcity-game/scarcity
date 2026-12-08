package com.pessimisticit.scarcity.pathfinding;

import com.pessimisticit.scarcity.world.model.Position;

/** Plane geometry for paths: x to the right, y up, so counter-clockwise is a left turn. */
final class Geometry {

    private Geometry() {
    }

    /** Twice the signed area of {@code a b c}: positive when {@code c} is left of the line from {@code a} to {@code b}. */
    static double cross(Position from, Position to, Position point) {
        return (to.x() - from.x()) * (point.y() - from.y()) - (to.y() - from.y()) * (point.x() - from.x());
    }

    /** The distance from {@code p} to the segment {@code a b}. */
    static double segmentDistance(Position from, Position to, Position point) {
        double dx = to.x() - from.x();
        double dy = to.y() - from.y();
        double length2 = dx * dx + dy * dy;
        double fraction = length2 == 0.0 ? 0.0
                : Math.clamp(((point.x() - from.x()) * dx + (point.y() - from.y()) * dy) / length2, 0.0, 1.0);
        return Math.hypot(from.x() + fraction * dx - point.x(), from.y() + fraction * dy - point.y());
    }

    /** The point {@code t} metres from {@code a} toward {@code b}. */
    static Position toward(Position from, Position to, double time) {
        double length = from.distanceTo(to);
        if (length == 0.0) {
            return from;
        }
        return new Position(from.x() + (to.x() - from.x()) * time / length, from.y() + (to.y() - from.y()) * time / length);
    }

    static Position midpoint(Position from, Position to) {
        return new Position((from.x() + to.x()) / 2, (from.y() + to.y()) / 2);
    }
}
