package com.pessimisticit.scarcity.pathfinding;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * An opening cut down to where the mover's centre may cross it: the points of the edge at least
 * the clearance from every solid polygon touching either cell. A convex polygon grown by the
 * clearance covers one stretch of a line, so each takes one interval off the edge; what is left
 * is the longest free stretch. Each end that moved records the polygon corner that stopped it,
 * for the path to turn round.
 */
final class Erosion {

    /** An opening as the mover crosses it: its ends, the corner each was cut back to (or null), and by how much. */
    record Opening(Position left, Position right, Position leftCorner, Position rightCorner, double clearance) {
    }

    /** The stretch of an opening's edge within the clearance of one polygon. */
    private record Cut(Interval interval, List<Position> polygon) {

        boolean startsAt(double along) {
            return Math.abs(interval.start() - along) <= 1e-9;
        }

        boolean endsAt(double along) {
            return Math.abs(interval.end() - along) <= 1e-9;
        }
    }

    /** How one polygon, grown by the clearance, lies over the edge from {@code from} to {@code to}. */
    private record Overlap(List<Position> polygon, Position from, Position to, double clearance) {

        /** The stretch {@code [start, end]} of the edge, {@code length} long, within the clearance; null if none. */
        Interval stretch(double length) {
            // Distance to a convex polygon is convex along a line: find its least, then each edge of the dip.
            double lo = 0.0;
            double hi = length;
            for (int i = 0; i < STEPS; i++) {
                double m1 = lo + (hi - lo) / 3;
                double m2 = hi - (hi - lo) / 3;
                if (at(m1) < at(m2)) {
                    hi = m2;
                } else {
                    lo = m1;
                }
            }
            double least = (lo + hi) / 2;
            if (at(least) >= clearance) {
                return null;
            }
            return new Interval(edge(least, 0.0), edge(least, length));
        }

        /** Where, between {@code inside} (within the clearance) and {@code toward}, the edge leaves the clearance. */
        private double edge(double inside, double toward) {
            if (at(toward) < clearance) {
                return toward;
            }
            double in = inside;
            double out = toward;
            for (int i = 0; i < STEPS; i++) {
                double mid = (in + out) / 2;
                if (at(mid) < clearance) {
                    in = mid;
                } else {
                    out = mid;
                }
            }
            return out;
        }

        private double at(double along) {
            return FloorGraph.distance(polygon, from.toward(to, along));
        }
    }

    private static final int STEPS = 60;

    private final FloorGraph graph;
    private final double preferredClearance;
    private final double leastClearance;
    private final Map<Position, List<Integer>> touching;
    private final List<List<Position>> solids;

    /**
     * Erosion against the graph's solid cells and {@code extra} polygons (cells refused for others
     * in them), by {@code clearance}, or by {@code least} where nothing of an opening is that clear
     * (its width is between the mover's diameter and twice the clearance).
     */
    Erosion(FloorGraph graph, double clearance, double least, List<List<Position>> extra) {
        this.graph = graph;
        this.preferredClearance = clearance;
        this.leastClearance = least;
        this.touching = new HashMap<>();
        this.solids = new ArrayList<>();
        List<List<Position>> all = new ArrayList<>(graph.solids());
        all.addAll(extra);
        for (List<Position> polygon : all) {
            int i = solids.size();
            solids.add(polygon);
            for (Position v : polygon) {
                touching.computeIfAbsent(v, vertex -> new ArrayList<>()).add(i);
            }
        }
    }

    /** The opening {@code link}, out of floor cell {@code from}, as the mover crosses it. */
    Opening opening(int from, int link) {
        Set<Integer> near = near(from, graph.neighbour(link));
        Opening preferred = opening(link, near, preferredClearance);
        if (preferred != null) {
            return preferred;
        }
        Opening squeezed = opening(link, near, leastClearance);
        if (squeezed != null) {
            return squeezed;
        }
        // Not even that clear anywhere: the search let it through on its width, so the middle.
        Position middle = graph.left(link).midpoint(graph.right(link));
        return new Opening(middle, middle, null, null, 0.0);
    }

    private Opening opening(int link, Set<Integer> near, double clearance) {
        Position left = graph.left(link);
        Position right = graph.right(link);
        double length = left.distanceTo(right);
        List<Cut> cuts = new ArrayList<>();
        for (int s : near) {
            List<Position> polygon = solids.get(s);
            Interval stretch = new Overlap(polygon, left, right, clearance).stretch(length);
            if (stretch != null) {
                cuts.add(new Cut(stretch, polygon));
            }
        }
        Interval free = longestFree(cuts, length);
        if (free.end() < free.start()) {
            return null;
        }
        Position leftEnd = left.toward(right, free.start());
        Position rightEnd = left.toward(right, free.end());
        return new Opening(leftEnd, rightEnd,
                free.start() > 0.0 ? corner(leftEnd,
                        cuts.stream().filter(cut -> cut.endsAt(free.start())), clearance) : null,
                free.end() < length ? corner(rightEnd,
                        cuts.stream().filter(cut -> cut.startsAt(free.end())), clearance) : null, clearance);
    }

    /** The solid polygons touching a vertex of either cell, ascending. */
    private Set<Integer> near(int firstCell, int secondCell) {
        Set<Integer> near = new LinkedHashSet<>();
        for (int cell : new int[] {firstCell, secondCell}) {
            for (Position v : graph.polygon(cell)) {
                near.addAll(touching.getOrDefault(v, List.of()));
            }
        }
        return near;
    }

    /**
     * The longest stretch of {@code [0, length]} outside every blocked interval; empty (end < start) if there is none.
     */
    private static Interval longestFree(List<Cut> blocked, double length) {
        List<Interval> sorted = new ArrayList<>(blocked.stream().map(Cut::interval).toList());
        sorted.sort((earlier, later) -> Double.compare(earlier.start(), later.start()));
        Interval best = new Interval(0.0, -1.0);
        double from = 0.0;
        for (Interval cut : sorted) {
            if (cut.start() > from && cut.start() - from > best.end() - best.start()) {
                best = new Interval(from, cut.start());
            }
            from = Math.max(from, cut.end());
        }
        if (length > from && length - from > best.end() - best.start()) {
            best = new Interval(from, length);
        }
        return best;
    }

    /** The corner nearest {@code point} of the polygons of {@code cuts}, if one is within the clearance of it. */
    private static Position corner(Position point, Stream<Cut> cuts, double clearance) {
        // Plus rounding: the end was found by halving.
        return cuts.flatMap(cut -> cut.polygon().stream())
                .filter(vertex -> point.distanceTo(vertex) <= clearance + 1e-6)
                .min(Comparator.comparingDouble(point::distanceTo)).orElse(null);
    }
}
