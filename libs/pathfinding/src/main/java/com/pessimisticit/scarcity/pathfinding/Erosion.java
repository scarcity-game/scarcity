package com.pessimisticit.scarcity.pathfinding;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
        List<List<Position>> all = new ArrayList<>(graph.solids);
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
        Set<Integer> near = near(from, graph.to[link]);
        Opening preferred = opening(link, near, preferredClearance);
        if (preferred != null) {
            return preferred;
        }
        Opening squeezed = opening(link, near, leastClearance);
        if (squeezed != null) {
            return squeezed;
        }
        // Not even that clear anywhere: the search let it through on its width, so the middle.
        Position middle = Geometry.midpoint(graph.left[link], graph.right[link]);
        return new Opening(middle, middle, null, null, 0.0);
    }

    private Opening opening(int link, Set<Integer> near, double clearance) {
        Position left = graph.left[link];
        Position right = graph.right[link];
        double length = left.distanceTo(right);
        List<Interval> blocked = new ArrayList<>();
        List<Integer> by = new ArrayList<>();
        for (int s : near) {
            Interval cut = cut(solids.get(s), left, right, length, clearance);
            if (cut != null) {
                blocked.add(cut);
                by.add(s);
            }
        }
        Interval free = longestFree(blocked, length);
        if (free.end() < free.start()) {
            return null;
        }
        Position leftEnd = Geometry.toward(left, right, free.start());
        Position rightEnd = Geometry.toward(left, right, free.end());
        return new Opening(leftEnd, rightEnd, corner(free.start() > 0.0, leftEnd, blocked, by, free.start(), 1, clearance),
                corner(free.end() < length, rightEnd, blocked, by, free.end(), 0, clearance), clearance);
    }

    /** The solid polygons touching a vertex of either cell, ascending. */
    private Set<Integer> near(int firstCell, int secondCell) {
        Set<Integer> near = new LinkedHashSet<>();
        for (int cell : new int[] {firstCell, secondCell}) {
            for (Position v : graph.polygons.get(cell)) {
                near.addAll(touching.getOrDefault(v, List.of()));
            }
        }
        return near;
    }

    /** The stretch {@code [start, end]} of the edge from {@code from} to {@code to}, {@code length} long, within the clearance of {@code polygon}; null if none. */
    private static Interval cut(List<Position> polygon, Position from, Position to, double length, double clearance) {
        // Distance to a convex polygon is convex along a line: find its least, then each edge of the dip.
        double lo = 0.0;
        double hi = length;
        for (int i = 0; i < STEPS; i++) {
            double m1 = lo + (hi - lo) / 3;
            double m2 = hi - (hi - lo) / 3;
            if (at(polygon, from, to, m1) < at(polygon, from, to, m2)) {
                hi = m2;
            } else {
                lo = m1;
            }
        }
        double least = (lo + hi) / 2;
        if (at(polygon, from, to, least) >= clearance) {
            return null;
        }
        return new Interval(edge(polygon, from, to, least, 0.0, clearance), edge(polygon, from, to, least, length, clearance));
    }

    /** Where, between {@code inside} (within the clearance) and {@code toward}, the edge leaves the clearance. */
    private static double edge(List<Position> polygon, Position from, Position to, double inside, double toward,
            double clearance) {
        if (at(polygon, from, to, toward) < clearance) {
            return toward;
        }
        double in = inside;
        double out = toward;
        for (int i = 0; i < STEPS; i++) {
            double mid = (in + out) / 2;
            if (at(polygon, from, to, mid) < clearance) {
                in = mid;
            } else {
                out = mid;
            }
        }
        return out;
    }

    private static double at(List<Position> polygon, Position from, Position to, double along) {
        return FloorGraph.distance(polygon, Geometry.toward(from, to, along));
    }

    /** The longest stretch of {@code [0, length]} outside every blocked interval; empty (end < start) if there is none. */
    private static Interval longestFree(List<Interval> blocked, double length) {
        List<Interval> sorted = new ArrayList<>(blocked);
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

    /**
     * The corner nearest {@code point} of a polygon whose cut has its end {@code which} (0: start, 1:
     * end) at {@code along}, if it is within the clearance (plus rounding) of it.
     */
    private Position corner(boolean moved, Position point, List<Interval> blocked, List<Integer> by, double along,
            int which, double clearance) {
        if (!moved) {
            return null;
        }
        Position best = null;
        for (int i = 0; i < blocked.size(); i++) {
            Interval cut = blocked.get(i);
            if (Math.abs((which == 0 ? cut.start() : cut.end()) - along) > 1e-9) {
                continue;
            }
            for (Position v : solids.get(by.get(i))) {
                if (point.distanceTo(v) <= clearance + 1e-6 && (best == null || point.distanceTo(v) < point.distanceTo(best))) {
                    best = v;
                }
            }
        }
        return best;
    }
}
