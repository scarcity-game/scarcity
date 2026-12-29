package com.pessimisticit.scarcity.pathfinding;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Segment;
import com.pessimisticit.scarcity.world.model.Shape;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Rounds the funnel's bends ({@link Rounding}) until every leg is clear, or it can do no more. The
 * funnel only turns round the corners of openings, and the rounded legs sit a little off its
 * lines, so a leg can still touch a wall: then the wall's corner nearest the leg becomes a circle
 * too, on the side of the leg it is on. An arc that swings into another wall is drawn tighter; an
 * arc that turns back on itself is a bend the path doesn't need, and goes.
 */
final class Refiner {

    /** The first leg that isn't clear, the shape it runs into, and the circles it runs from and to. */
    private record Snag(Segment leg, Shape shape, int before, int after) {
    }

    private final Probe probe;
    private final double clearance;
    /** The least radius a circle is tightened to: a leg round it is still clear of its corner. */
    private final double tightest;
    /** The centres of the circles removed as backward in this {@link #refine}. */
    private final Set<Position> dropped;

    Refiner(Probe probe) {
        this.probe = probe;
        this.dropped = new HashSet<>();
        this.clearance = probe.radius() + Pathfinder.MARGIN;
        this.tightest = probe.radius() + Pathfinder.TIGHT;
    }

    /** The waypoints after {@code from} round {@code circles} (the first {@code from}, the last the goal). */
    List<Position> refine(Position from, List<Rounding.Circle> circles) {
        List<Rounding.Circle> remaining = new ArrayList<>(circles);
        Rounding.Rounded rounded = new Rounding(remaining).round();
        for (int round = 0; round < 4 * circles.size() + 16; round++) {
            if (!rounded.backward().isEmpty()) {
                dropped.add(remaining.remove((int) rounded.backward().getFirst()).centre());
            } else if (!adjust(from, remaining, rounded)) {
                return rounded.points();
            }
            rounded = new Rounding(remaining).round();
        }
        return rounded.points();
    }

    /**
     * Changes {@code circles} for the first leg of {@code rounded} that isn't clear; false if all are, or there's
     * nothing to do.
     */
    private boolean adjust(Position from, List<Rounding.Circle> circles, Rounding.Rounded rounded) {
        List<Position> points = rounded.points();
        Position at = from;
        for (int k = 0; k < points.size(); k++) {
            Position next = points.get(k);
            Entity hit = probe.hit(at, next, k == points.size() - 1);
            if (hit != null) {
                int before = k == 0 ? 0 : rounded.owners().get(k - 1);
                return change(circles, new Snag(new Segment(at, next), hit.shape(), before, rounded.owners().get(k)));
            }
            at = next;
        }
        return false;
    }

    private boolean change(List<Rounding.Circle> circles, Snag snag) {
        Optional<Rounding.Circle> corner = corner(snag, circles);
        if (corner.isEmpty() || snag.before() == snag.after()) {
            return tighten(circles, snag.after());
        }
        circles.add(snag.after(), corner.get());
        return true;
    }

    /**
     * Whether {@code position} is a circle's centre already, or was one the path turned back on (adding it again would
     * loop).
     */
    private boolean taken(List<Rounding.Circle> circles, Position position) {
        return dropped.contains(position) || circles.stream().anyMatch(existing -> existing.centre().equals(position));
    }

    private boolean tighten(List<Rounding.Circle> circles, int i) {
        Rounding.Circle circle = circles.get(i);
        if (circle.radius() <= tightest + 1e-9) {
            return false;
        }
        circles.set(i, circle.withRadius(Math.max(tightest, (circle.radius() + tightest) / 2)));
        return true;
    }

    /**
     * The circle to go round so the leg misses the shape: the disc itself, or the polygon's corner
     * nearest the leg, whichever isn't among {@code circles} yet; empty when there is none.
     */
    private Optional<Rounding.Circle> corner(Snag snag, List<Rounding.Circle> circles) {
        Segment leg = snag.leg();
        return switch (snag.shape()) {
            case Shape.Circle disc -> Optional.of(disc.position()).filter(centre -> !taken(circles, centre))
                    .map(centre -> beside(leg, centre, disc.radius() + clearance));
            case Shape.Polygon polygon -> polygon.vertices().stream().filter(vertex -> !taken(circles, vertex))
                    .min(Comparator.comparingDouble(leg::hypotDistance))
                    .map(vertex -> beside(leg, vertex, clearance));
        };
    }

    private static Rounding.Circle beside(Segment leg, Position centre, double radius) {
        return new Rounding.Circle(centre, leg.from().cross(leg.to(), centre) >= 0.0 ? Side.LEFT : Side.RIGHT, radius);
    }
}
