package com.pessimisticit.scarcity.world.model.mesh;

import com.pessimisticit.scarcity.world.model.ConvexOutline;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Segment;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Distances to the blocked part of a mesh: every non-floor cell, and every edge where the tiling
 * ends (docs/areas.md, "Cells"). A best-first search from the query's own cells, through floor
 * cells only, finds blockers nearest first. The way from a point to its nearest blocker crosses
 * only floor cells, each no farther than that blocker, so the search can stop there.
 */
final class Blocked {

    /** How many equal steps a width samples along its edge before narrowing on the widest. */
    static final int SAMPLES = 32;
    /** Golden-section steps that narrow on the widest point: the bracket shrinks to about 1e-8 of it. */
    private static final int REFINE = 40;
    private static final double GOLDEN = (Math.sqrt(5.0) - 1.0) / 2.0;

    /** Something that blocks: a non-floor cell's polygon, or an edge where the tiling ends. */
    private record Blocker(ConvexOutline convexOutline, Segment segment) {
        double distance(Position point) {
            return convexOutline != null ? convexOutline.distance(point) : segment.distance(point);
        }

        /** From the nearest point of {@code edge}. */
        double distance(Segment edge) {
            return convexOutline != null ? convexOutline.distance(edge) : edge.distance(segment);
        }
    }

    /** What the search measures from: a point or a segment. */
    private interface Query {
        double toOutline(ConvexOutline outline);

        double toSegment(Segment segment);
    }

    private record FromPoint(Position position) implements Query {
        @Override
        public double toOutline(ConvexOutline outline) {
            return outline.distance(position);
        }

        @Override
        public double toSegment(Segment segment) {
            return segment.distance(position);
        }
    }

    private record FromSegment(Segment segment) implements Query {
        @Override
        public double toOutline(ConvexOutline outline) {
            return outline.distance(segment);
        }

        @Override
        public double toSegment(Segment other) {
            return segment.distance(other);
        }
    }

    /** A cell or a tiling-end edge waiting in the search, by its distance from the query. */
    private record Entry(double distance, String cell, Segment segment) {
    }

    /** Told each blocker as it is found, nearest first; the search stops at {@link #bound}. */
    private interface Visitor {
        double bound();

        void found(Blocker blocker, double distance);
    }

    /** The distance to the nearest blocker found. */
    private static final class Closest implements Visitor {
        private double distance;

        Closest() {
            this.distance = Double.POSITIVE_INFINITY;
        }

        @Override
        public double bound() {
            return distance;
        }

        @Override
        public void found(Blocker blocker, double found) {
            distance = Math.min(distance, found);
        }
    }

    /**
     * The blockers that bound the widest point of an edge, and per step along it the distance to the nearest of them.
     */
    private static final class Widest implements Visitor {
        private final Segment segment;
        private final double halfStep;
        private final List<Blocker> blockers;
        private final double[] steps;
        private double bound;

        Widest(Segment segment) {
            this.segment = segment;
            this.halfStep = segment.from().distanceTo(segment.to()) / (2.0 * SAMPLES);
            this.blockers = new ArrayList<>();
            this.steps = new double[SAMPLES + 1];
            Arrays.fill(steps, Double.POSITIVE_INFINITY);
            this.bound = Double.POSITIVE_INFINITY;
        }

        @Override
        public double bound() {
            return bound;
        }

        @Override
        public void found(Blocker blocker, double distance) {
            blockers.add(blocker);
            double highest = 0.0;
            for (int k = 0; k <= SAMPLES; k++) {
                steps[k] = Math.min(steps[k], blocker.distance(segment.along((double) k / SAMPLES)));
                highest = Math.max(highest, steps[k]);
            }
            bound = highest + halfStep;
        }

        /** The greatest distance from a point of the edge to the nearest blocker; infinity with no blocker. */
        double greatest() {
            if (blockers.isEmpty()) {
                return Double.POSITIVE_INFINITY;
            }
            int best = best(steps);
            double lo = Math.max(0.0, (best - 1.0) / SAMPLES);
            double hi = Math.min(1.0, (best + 1.0) / SAMPLES);
            // Between those steps the gap is at most half a step above the best: a blocker farther
            // than that from every point there is never the nearest one.
            double reach = steps[best] + halfStep;
            Segment window = new Segment(segment.along(lo), segment.along(hi));
            List<Blocker> near = blockers.stream().filter(blocker -> blocker.distance(window) <= reach).toList();
            return refine(steps, best, fraction -> nearest(near, segment.along(fraction)));
        }
    }

    private final MeshIndex index;

    Blocked(MeshIndex index) {
        this.index = index;
    }

    /** From the centroid of a floor cell to the nearest blocker. */
    double clearance(String floor, Position centroid) {
        Closest closest = new Closest();
        search(new FromPoint(centroid), List.of(floor), closest);
        return closest.distance;
    }

    /**
     * Twice the greatest distance from a point of {@code edge}, between
     * the floor cells {@code first} and {@code second}, to the nearest blocker: the widest disc that crosses
     * it. Blockers are gathered nearest the edge first, until none left can be nearer than the
     * widest point. While gathering, that point is bounded from the {@link #SAMPLES} steps alone,
     * kept up to date one blocker at a time: the distance to the nearest blocker changes no faster
     * than the point moves, so between two steps it is at most half a step above the higher. The
     * widest point is found once at the end, from those steps and, near the best of them, from
     * only the blockers that can be the nearest there.
     */
    double width(String first, String second, Segment edge) {
        Widest widest = new Widest(edge);
        search(new FromSegment(edge), List.of(first, second), widest);
        return 2.0 * widest.greatest();
    }

    private void search(Query query, Collection<String> seeds, Visitor visitor) {
        PriorityQueue<Entry> queue =
                new PriorityQueue<>((left, right) -> Double.compare(left.distance(), right.distance()));
        Set<String> seen = new HashSet<>(seeds);
        seeds.forEach(id -> queue.add(new Entry(query.toOutline(new ConvexOutline(index.polygon(id))), id, null)));
        while (!queue.isEmpty() && queue.peek().distance() < visitor.bound()) {
            Entry entry = queue.poll();
            if (entry.cell() == null) {
                visitor.found(new Blocker(null, entry.segment()), entry.distance());
            } else if (!index.open(entry.cell())) {
                visitor.found(new Blocker(new ConvexOutline(index.polygon(entry.cell())), null), entry.distance());
            } else {
                expand(query, entry.cell(), seen, queue);
            }
        }
    }

    private void expand(Query query, String id, Set<String> seen, PriorityQueue<Entry> queue) {
        List<Position> polygon = index.polygon(id);
        int size = polygon.size();
        for (int i = 0; i < size; i++) {
            String other = index.across(id, i);
            if (other == null) {
                Segment edge = new Segment(polygon.get(i), polygon.get((i + 1) % size));
                queue.add(new Entry(query.toSegment(edge), null, edge));
            } else if (seen.add(other)) {
                queue.add(new Entry(query.toOutline(new ConvexOutline(index.polygon(other))), other, null));
            }
        }
    }

    private static double nearest(List<Blocker> blockers, Position point) {
        double best = Double.POSITIVE_INFINITY;
        for (Blocker blocker : blockers) {
            best = Math.min(best, blocker.distance(point));
        }
        return best;
    }

    /** A value along an edge, by the fraction of the way, 0 to 1. */
    private interface Curve {
        double at(double fraction);
    }

    /** The first of the steps with the greatest value. */
    private static int best(double[] steps) {
        int best = 0;
        for (int k = 1; k < steps.length; k++) {
            if (steps[k] > steps[best]) {
                best = k;
            }
        }
        return best;
    }

    /**
     * The greatest value of {@code curve} near the best of {@link #SAMPLES} equal steps over [0, 1]: a golden-section
     * search in the steps either side of it. {@code curve} is the least of convex distances, so it peaks where two of
     * them cross or at an end; the sampling finds that peak's neighbourhood unless two peaks lie within one step, an
     * error under 1/64 of the edge.
     */
    private static double refine(double[] steps, int best, Curve curve) {
        double lo = Math.max(0.0, (best - 1.0) / SAMPLES);
        double hi = Math.min(1.0, (best + 1.0) / SAMPLES);
        for (int i = 0; i < REFINE; i++) {
            double m1 = hi - GOLDEN * (hi - lo);
            double m2 = lo + GOLDEN * (hi - lo);
            if (curve.at(m1) < curve.at(m2)) {
                lo = m1;
            } else {
                hi = m2;
            }
        }
        return Math.max(steps[best], curve.at((lo + hi) / 2.0));
    }
}
