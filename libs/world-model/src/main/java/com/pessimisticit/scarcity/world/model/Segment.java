package com.pessimisticit.scarcity.world.model;

/** The straight line between two points, ends included. */
public record Segment(Position from, Position to) {

    /** The point a fraction {@code fraction} of the way from {@code from} to {@code to}. */
    public Position along(double fraction) {
        return new Position(from.x() + (to.x() - from.x()) * fraction, from.y() + (to.y() - from.y()) * fraction);
    }

    /** The point of the segment nearest {@code point}. */
    public Position nearest(Position point) {
        double fraction = fraction(point);
        return new Position(from.x() + fraction * (to.x() - from.x()), from.y() + fraction * (to.y() - from.y()));
    }

    /** From {@code point} to the segment: exactly {@code nearest(point).distanceTo(point)}. */
    public double distance(Position point) {
        double fraction = fraction(point);
        double dx = point.x() - (from.x() + fraction * (to.x() - from.x()));
        double dy = point.y() - (from.y() + fraction * (to.y() - from.y()));
        return Math.sqrt(dx * dx + dy * dy);
    }

    /**
     * {@link #distance(Position)} taken with {@link Math#hypot}: the two can differ in the last bits, which the paths
     * found may depend on.
     */
    public double hypotDistance(Position point) {
        Position nearest = nearest(point);
        return Math.hypot(nearest.x() - point.x(), nearest.y() - point.y());
    }

    /**
     * {@link #distance(Position)}, rounded as when {@code point} is taken relative to {@code from} before the
     * projection is subtracted: the two can differ in the last bits, which what a seed generates may depend on.
     */
    public double offsetDistance(Position point) {
        double fraction = fraction(point);
        double dx = point.x() - from.x() - fraction * (to.x() - from.x());
        double dy = point.y() - from.y() - fraction * (to.y() - from.y());
        return Math.sqrt(dx * dx + dy * dy);
    }

    /** Whether the two meet, touching included. */
    public boolean meets(Segment other) {
        double fromSide = other.from.cross(other.to, from);
        double toSide = other.from.cross(other.to, to);
        double otherFromSide = from.cross(to, other.from);
        double otherToSide = from.cross(to, other.to);
        if (straddles(fromSide, toSide) && straddles(otherFromSide, otherToSide)) {
            return true;
        }
        return other.touches(fromSide, from) || other.touches(toSide, to)
                || touches(otherFromSide, other.from) || touches(otherToSide, other.to);
    }

    /** Between the two segments: 0 when they meet. */
    public double distance(Segment other) {
        if (meets(other)) {
            return 0.0;
        }
        return Math.min(Math.min(other.distance(from), other.distance(to)),
                Math.min(distance(other.from), distance(other.to)));
    }

    private static boolean straddles(double first, double second) {
        return first > 0.0 && second < 0.0 || first < 0.0 && second > 0.0;
    }

    /** Whether {@code point}, {@code side} from the segment's line, lies on the segment. */
    private boolean touches(double side, Position point) {
        return side == 0.0 && distance(point) == 0.0;
    }

    /** How far along, 0 to 1, the point nearest {@code point} is; 0 on a segment of no length. */
    private double fraction(Position point) {
        double dx = to.x() - from.x();
        double dy = to.y() - from.y();
        double length2 = dx * dx + dy * dy;
        return length2 == 0.0 ? 0.0 : Math.clamp(((point.x() - from.x()) * dx + (point.y() - from.y()) * dy) / length2, 0.0, 1.0);
    }
}
