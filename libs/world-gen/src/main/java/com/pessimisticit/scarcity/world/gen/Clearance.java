package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** How far each open cell's centroid is from the nearest wall: the walls {@link CellGraph#walls} would make. */
final class Clearance {

    private Clearance() {
    }

    /** The least of the distances offered to it, from infinity down; unlike a bare double it can be updated from inside a lambda. */
    private static final class RunningMinimum {
        private double least;

        RunningMinimum() {
            least = Double.POSITIVE_INFINITY;
        }

        double least() {
            return least;
        }

        void offer(double distance) {
            least = Math.min(least, distance);
        }
    }

    /** Per cell, the distance from its centroid to the nearest wall cell; infinite for rock and when there is no wall. */
    static double[] of(CellGraph graph, BitSet open) {
        return of(graph, open, walls(graph, open));
    }

    /** {@link #of(CellGraph, BitSet)} against these walls, as {@link #walls} gives them. */
    static double[] of(CellGraph graph, BitSet open, PolygonGrid walls) {
        double[] clearance = new double[graph.size()];
        Arrays.fill(clearance, Double.POSITIVE_INFINITY);
        open.stream().forEach(cell -> clearance[cell] = nearest(graph.centroid(cell), walls));
        return clearance;
    }

    /** The solid cells that touch an open one (share a vertex with it): the walls, in a grid. */
    static PolygonGrid walls(CellGraph graph, BitSet open) {
        Set<Position> vertices = new HashSet<>();
        open.stream().forEach(cell -> vertices.addAll(graph.polygon(cell)));
        List<List<Position>> walls = new ArrayList<>();
        double sizes = 0.0;
        for (int c = 0; c < graph.size(); c++) {
            if (!open.get(c) && graph.polygon(c).stream().anyMatch(vertices::contains)) {
                walls.add(graph.polygon(c));
                sizes += extent(graph.polygon(c));
            }
        }
        return new PolygonGrid(walls, walls.isEmpty() ? 1.0 : Math.max(0.05, sizes / walls.size()));
    }

    private static double extent(List<Position> polygon) {
        double x0 = Double.POSITIVE_INFINITY;
        double x1 = Double.NEGATIVE_INFINITY;
        double y0 = Double.POSITIVE_INFINITY;
        double y1 = Double.NEGATIVE_INFINITY;
        for (Position p : polygon) {
            x0 = Math.min(x0, p.x());
            x1 = Math.max(x1, p.x());
            y0 = Math.min(y0, p.y());
            y1 = Math.max(y1, p.y());
        }
        return Math.max(x1 - x0, y1 - y0);
    }

    /**
     * The distance from {@code position} to the nearest wall: searching ever wider round {@code position} until
     * the nearest found lies inside the reach searched, so no wall outside it can be nearer.
     */
    static double nearest(Position position, PolygonGrid walls) {
        double reach = 1.0;
        while (true) {
            RunningMinimum minimum = new RunningMinimum();
            walls.near(position.x(), position.y(), position.x(), position.y(), reach, index -> minimum.offer(toWall(position, walls.polygon(index))));
            if (minimum.least() <= reach || reach > walls.span()) {
                return minimum.least();
            }
            reach *= 2;
        }
    }

    private static double toWall(Position position, List<Position> wall) {
        double best = Double.POSITIVE_INFINITY;
        for (int index = 0; index < wall.size(); index++) {
            best = Math.min(best, toSegment(position, wall.get(index), wall.get((index + 1) % wall.size())));
        }
        return best;
    }

    static double toSegment(Position position, Position start, Position end) {
        double ex = end.x() - start.x();
        double ey = end.y() - start.y();
        double fraction = Math.clamp(((position.x() - start.x()) * ex + (position.y() - start.y()) * ey) / (ex * ex + ey * ey), 0.0, 1.0);
        double dx = position.x() - start.x() - fraction * ex;
        double dy = position.y() - start.y() - fraction * ey;
        return Math.sqrt(dx * dx + dy * dy);
    }
}
