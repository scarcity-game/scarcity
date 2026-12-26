package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.LongStream;

/**
 * The Voronoi cells of some sites in a box, by half-plane clipping: each cell starts as the box and
 * is cut by the bisector with every site near enough to matter. Each corner of a cell remembers
 * the two lines it lies on ({@link Corner}), so {@link VoronoiVertices} can compute every shared
 * vertex once and give each cell that has it the same position.
 */
final class VoronoiCells {

    /** The box's sides, as the lines of a {@link Corner}: negative, so never a site's index. */
    static final int BOTTOM = -1;
    static final int RIGHT = -2;
    static final int TOP = -3;
    static final int LEFT = -4;

    /**
     * A vertex of a cell being clipped, and the two lines it lies on: a site's index {@code j} for
     * the bisector between the cell's site and site {@code j}, or a side of the box.
     */
    record Corner(Position at, int lineA, int lineB) {

        /** The line this corner shares with {@code next}: the edge between them lies on it. */
        int lineTo(Corner next) {
            return lineA == next.lineA || lineA == next.lineB ? lineA : lineB;
        }

        /**
         * The vertex's key in the cell of {@code site}: the site and the two lines, ascending, each once (sides are
         * negative).
         */
        List<Integer> key(int site) {
            // Sorted by hand, not with a stream: this runs twice for every corner of every cell.
            int first = site;
            int second = lineA;
            int third = lineB;
            if (first > second) {
                int swap = first;
                first = second;
                second = swap;
            }
            if (second > third) {
                int swap = second;
                second = third;
                third = swap;
            }
            if (first > second) {
                int swap = first;
                first = second;
                second = swap;
            }
            if (first == second) {
                return second == third ? List.of(first) : List.of(first, third);
            }
            return second == third ? List.of(first, second) : List.of(first, second, third);
        }
    }

    private final double width;
    private final double height;
    private final List<Position> sites;
    private final double spacing;
    /** The sites, each a one-vertex polygon. */
    private final PolygonGrid grid;

    /** The cells of {@code sites} in the box [0, width] by [0, height]. */
    VoronoiCells(double width, double height, List<Position> sites) {
        this.width = width;
        this.height = height;
        this.sites = sites;
        this.spacing = Math.sqrt(width * height / Math.max(1, sites.size()));
        this.grid = new PolygonGrid(sites.stream().map(List::of).toList(), Math.max(spacing, 1e-6));
    }

    /** One convex, counter-clockwise polygon per site, clipped to the box. */
    List<List<Position>> clip() {
        return corners().stream()
                .map(cell -> cell.stream().map(Corner::at).toList()).toList();
    }

    /** One cell per site, as its corners. */
    List<List<Corner>> corners() {
        List<List<Corner>> cells = new ArrayList<>(sites.size());
        for (int i = 0; i < sites.size(); i++) {
            cells.add(cell(i));
        }
        return cells;
    }

    private List<Corner> cell(int i) {
        Position site = sites.get(i);
        List<Corner> polygon = List.of(new Corner(new Position(0.0, 0.0), LEFT, BOTTOM),
                new Corner(new Position(width, 0.0), BOTTOM, RIGHT),
                new Corner(new Position(width, height), RIGHT, TOP),
                new Corner(new Position(0.0, height), TOP, LEFT));
        // The other sites nearest first, a band of distances at a time (#371): the order is the
        // one a sort of all of them gives, but only the sites near enough to cut are looked at.
        double inner = -1.0;
        double outer = 2.0 * spacing;
        while (inner < grid.span()) {
            for (long key : band(i, inner, outer)) {
                int j = (int) key;
                Position other = sites.get(j);
                if (site.distanceTo(other) > 2.0 * reach(polygon, site) + 1e-9) {
                    return polygon;
                }
                polygon = cut(polygon, site, other, j);
            }
            inner = outer;
            outer *= 2;
        }
        return polygon;
    }

    /**
     * The other sites whose distance, as a float, is over {@code inner} and at most {@code outer},
     * nearest first, as {@code (float distance bits << 32) | index}: a sortable long.
     */
    private long[] band(int i, double inner, double outer) {
        Position site = sites.get(i);
        LongStream.Builder keys = LongStream.builder();
        grid.near(PolygonGrid.Window.around(site, outer * (1 + 1e-6)), other -> {
            float distance = (float) site.distanceTo(sites.get(other));
            if (other != i && distance > inner && distance <= outer) {
                keys.add(((long) Float.floatToIntBits(distance) << 32) | other);
            }
        });
        long[] sorted = keys.build().toArray();
        Arrays.sort(sorted);
        return sorted;
    }

    private static double reach(List<Corner> polygon, Position site) {
        double far = 0.0;
        for (Corner v : polygon) {
            far = Math.max(far, site.distanceTo(v.at()));
        }
        return far;
    }

    /**
     * The part of {@code polygon} nearer {@code site} than {@code other}, site {@code j}
     * (Sutherland-Hodgman, one half-plane). A new corner lies on the bisector and on the edge's line.
     */
    private static List<Corner> cut(List<Corner> polygon, Position site, Position other, int j) {
        double nx = other.x() - site.x();
        double ny = other.y() - site.y();
        if (nx == 0.0 && ny == 0.0) {
            return polygon;
        }
        double limit = (nx * (site.x() + other.x()) + ny * (site.y() + other.y())) / 2.0;
        List<Corner> out = new ArrayList<>(polygon.size() + 1);
        for (int k = 0; k < polygon.size(); k++) {
            Corner current = polygon.get(k);
            Corner next = polygon.get((k + 1) % polygon.size());
            double currentOffset = nx * current.at().x() + ny * current.at().y() - limit;
            double nextOffset = nx * next.at().x() + ny * next.at().y() - limit;
            if (currentOffset <= 0.0) {
                out.add(current);
            }
            if ((currentOffset < 0.0 && nextOffset > 0.0) || (currentOffset > 0.0 && nextOffset < 0.0)) {
                double fraction = currentOffset / (currentOffset - nextOffset);
                Position at = new Position(current.at().x() + fraction * (next.at().x() - current.at().x()),
                        current.at().y() + fraction * (next.at().y() - current.at().y()));
                out.add(new Corner(at, current.lineTo(next), j));
            }
        }
        return out;
    }

    /** The centre of mass of a polygon, or its vertex average when it has no area. */
    static Position centroid(List<Position> polygon) {
        double twiceArea = 0.0;
        double cx = 0.0;
        double cy = 0.0;
        for (int k = 0; k < polygon.size(); k++) {
            Position posA = polygon.get(k);
            Position posB = polygon.get((k + 1) % polygon.size());
            double cross = posA.x() * posB.y() - posB.x() * posA.y();
            twiceArea += cross;
            cx += cross * (posA.x() + posB.x());
            cy += cross * (posA.y() + posB.y());
        }
        if (!(twiceArea > 1e-12)) {
            return new Position(polygon.stream().mapToDouble(Position::x).average().orElse(0.0),
                    polygon.stream().mapToDouble(Position::y).average().orElse(0.0));
        }
        return new Position(cx / (3.0 * twiceArea), cy / (3.0 * twiceArea));
    }
}
