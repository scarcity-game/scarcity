package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Voronoi cells whose shared vertices are equal {@link Position}s by construction (#352). Each
 * vertex of a clipped cell lies on two lines, each a bisector with another site or a side of the
 * box ({@link VoronoiCells.Corner}); with the cell's own site they are its <em>key</em>, and the
 * position is computed once per key: the circumcentre of three sites, a bisector meeting a side,
 * or a corner of the box. Every cell meeting at a vertex has the same key, so it gets the same
 * position, and an edge between two cells is the same two positions in both: no T-junction.
 *
 * <p>Rounding can still make two keys of nearly cocircular sites land within {@link #MERGE} of
 * each other, an edge shorter than any rounding error; such positions are one, for every cell.
 */
final class VoronoiVertices {

    /** Metres within which two computed vertices are one. */
    static final double MERGE = 1e-9;
    /** How far a computed vertex may lie from the clipped one before it is a bug, in metres. */
    private static final double AGREE = 1e-6;

    private final double width;
    private final double height;
    private final List<Position> sites;
    /** Each key's position, computed once. */
    private final Map<List<Integer>, Position> placed;

    /** The vertices of the cells of {@code sites} in the box [0, width] by [0, height]. */
    VoronoiVertices(double width, double height, List<Position> sites) {
        this.width = width;
        this.height = height;
        this.sites = sites;
        this.placed = new HashMap<>();
    }

    /** One convex, counter-clockwise polygon per site that keeps an area, in site order. */
    List<List<Position>> cells() {
        List<List<VoronoiCells.Corner>> clipped = new VoronoiCells(width, height, sites).corners();
        placeAll(clipped);
        Map<Position, Position> merged = merge(placed.values());
        List<List<Position>> cells = new ArrayList<>(clipped.size());
        for (int i = 0; i < clipped.size(); i++) {
            List<Position> polygon = polygon(i, clipped.get(i), merged);
            if (polygon.size() >= 3) {
                cells.add(polygon);
            }
        }
        return cells;
    }

    /** Every corner's position, computed once per key, checked against where clipping put it. */
    private void placeAll(List<List<VoronoiCells.Corner>> clipped) {
        for (int i = 0; i < clipped.size(); i++) {
            for (VoronoiCells.Corner corner : clipped.get(i)) {
                List<Integer> key = corner.key(i);
                Position at = placed.computeIfAbsent(key, this::place);
                if (at.distanceTo(corner.at()) > AGREE) {
                    throw new IllegalStateException("voronoi: vertex " + key + " computed at " + at
                            + ", clipped at " + corner.at());
                }
            }
        }
    }

    /** Cell {@code i}'s corners at their merged positions, a vertex merged into the one before it left out. */
    private List<Position> polygon(int i, List<VoronoiCells.Corner> corners, Map<Position, Position> merged) {
        List<Position> polygon = new ArrayList<>();
        for (VoronoiCells.Corner corner : corners) {
            Position at = merged.get(placed.get(corner.key(i)));
            if (polygon.isEmpty() || !polygon.getLast().equals(at)) {
                polygon.add(at);
            }
        }
        if (polygon.size() > 1 && polygon.getFirst().equals(polygon.getLast())) {
            polygon.removeLast();
        }
        return List.copyOf(polygon);
    }

    /** Where the lines of {@code key} meet, from the sites in ascending order so every cell agrees. */
    private Position place(List<Integer> key) {
        List<Integer> sides = key.stream().filter(keyElement -> keyElement < 0).toList();
        List<Position> on = key.stream().filter(keyElement -> keyElement >= 0).map(sites::get).toList();
        return switch (sides.size()) {
            case 0 -> circumcentre(on.get(0), on.get(1), on.get(2));
            case 1 -> onSide(on.get(0), on.get(1), sides.getFirst());
            default -> corner(sides.get(0), sides.get(1));
        };
    }

    private static Position circumcentre(Position first, Position second, Position third) {
        double secondDx = second.x() - first.x();
        double secondDy = second.y() - first.y();
        double thirdDx = third.x() - first.x();
        double thirdDy = third.y() - first.y();
        double divisor = 2.0 * (secondDx * thirdDy - secondDy * thirdDx);
        double secondSq = secondDx * secondDx + secondDy * secondDy;
        double thirdSq = thirdDx * thirdDx + thirdDy * thirdDy;
        return new Position(first.x() + (thirdDy * secondSq - secondDy * thirdSq) / divisor,
                first.y() + (secondDx * thirdSq - thirdDx * secondSq) / divisor);
    }

    /** Where the bisector of {@code first} and {@code second} meets a side: that side's coordinate is exact. */
    private Position onSide(Position first, Position second, int side) {
        double rhs = second.x() * second.x() + second.y() * second.y() - first.x() * first.x() - first.y() * first.y();
        double dx = 2.0 * (second.x() - first.x());
        double dy = 2.0 * (second.y() - first.y());
        return switch (side) {
            case VoronoiCells.BOTTOM -> new Position(rhs / dx, 0.0);
            case VoronoiCells.TOP -> new Position((rhs - dy * height) / dx, height);
            case VoronoiCells.LEFT -> new Position(0.0, rhs / dy);
            case VoronoiCells.RIGHT -> new Position(width, (rhs - dx * width) / dy);
            default -> throw new IllegalArgumentException("side: " + side);
        };
    }

    private Position corner(int side1, int side2) {
        boolean right = side1 == VoronoiCells.RIGHT || side2 == VoronoiCells.RIGHT;
        boolean top = side1 == VoronoiCells.TOP || side2 == VoronoiCells.TOP;
        return new Position(right ? width : 0.0, top ? height : 0.0);
    }

    /**
     * Each position to the one standing for every position within {@link #MERGE} of it, joined
     * transitively: the least by x then y, so the choice doesn't depend on order.
     */
    private static Map<Position, Position> merge(Collection<Position> positions) {
        List<Position> sorted = positions.stream().distinct()
                .sorted((first, second) -> first.x() != second.x()
                        ? Double.compare(first.x(), second.x())
                        : Double.compare(first.y(), second.y()))
                .toList();
        int[] parent = new int[sorted.size()];
        for (int i = 0; i < parent.length; i++) {
            parent[i] = i;
            for (int j = i - 1; j >= 0 && sorted.get(i).x() - sorted.get(j).x() <= MERGE; j--) {
                if (sorted.get(i).distanceTo(sorted.get(j)) <= MERGE) {
                    int own = root(parent, i);
                    int near = root(parent, j);
                    parent[Math.max(own, near)] = Math.min(own, near);
                }
            }
        }
        Map<Position, Position> to = new HashMap<>();
        for (int i = 0; i < parent.length; i++) {
            to.put(sorted.get(i), sorted.get(root(parent, i)));
        }
        return to;
    }

    private static int root(int[] parent, int i) {
        int top = i;
        while (parent[top] != top) {
            top = parent[top];
        }
        return top;
    }
}
