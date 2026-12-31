package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.ConvexOutline;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Convex cells that meet edge to edge, being reshaped ({@link Seam}): a vertex moves for every cell that holds it at
 * once, and two cells become one, so they go on sharing exact vertices. No change leaves a cell that isn't convex, or
 * moves a vertex off the box's side.
 */
final class Patchwork {

    /** Twice a triangle's area, in m², within which its corners are in a line: rounding. */
    private static final double STRAIGHT = 1e-12;

    /** The cells by number; null where one is gone. */
    private final List<List<Position>> cells;
    private final Map<Position, Set<Integer>> holders;
    /** The box's lower-left and upper-right corners. */
    private final List<Position> bounds;

    /** The cells {@code polygons} of the box {@code bounds}. */
    Patchwork(List<List<Position>> polygons, List<Position> bounds) {
        this.bounds = bounds;
        this.cells = new ArrayList<>(polygons);
        this.holders = new HashMap<>();
        for (int cell = 0; cell < cells.size(); cell++) {
            file(cell);
        }
    }

    private void file(int cell) {
        for (Position vertex : cells.get(cell)) {
            holders.computeIfAbsent(vertex, _ -> new TreeSet<>()).add(cell);
        }
    }

    private void unfile(int cell) {
        for (Position vertex : Objects.requireNonNullElse(cells.get(cell), List.<Position>of())) {
            Set<Integer> holding = holders.get(vertex);
            if (holding != null) {
                holding.remove(cell);
                if (holding.isEmpty()) {
                    holders.remove(vertex);
                }
            }
        }
    }

    /** How many cells there are numbers for, those that are gone counted. */
    int size() {
        return cells.size();
    }

    /** The cell's polygon; null when it is gone. */
    List<Position> cell(int cell) {
        return cells.get(cell);
    }

    /** The cells that are left, in order. */
    List<List<Position>> cells() {
        return cells.stream().filter(Objects::nonNull).toList();
    }

    /** The cells that have {@code vertex}, in order. */
    Set<Integer> holders(Position vertex) {
        return holders.getOrDefault(vertex, Set.of());
    }

    /** Every vertex, in no set order. */
    Set<Position> vertices() {
        return holders.keySet();
    }

    /** Which cells may go when a move leaves them without area. */
    @FunctionalInterface
    interface Vanishing {
        boolean may(List<Position> polygon);
    }

    /**
     * Moves the vertex {@code from} to {@code to} in every cell, if each stays convex and of some area or is one that
     * {@code vanishing} lets go. Onto another vertex only when a cell has both.
     *
     * @return whether it moved
     */
    boolean move(Position from, Position to, Vanishing vanishing) {
        List<Integer> moved = List.copyOf(holders(from));
        if (moved.isEmpty() || from.equals(to) || onBox(from)) {
            return false;
        }
        if (holders.containsKey(to) && moved.stream().noneMatch(holders.get(to)::contains)) {
            return false;
        }
        Map<Integer, List<Position>> after = new HashMap<>();
        for (int cell : moved) {
            List<Position> polygon = replaced(cells.get(cell), from, to);
            if (!convex(polygon)) {
                if (!vanishing.may(polygon)) {
                    return false;
                }
                polygon = null;
            }
            after.put(cell, polygon);
        }
        moved.forEach(cell -> set(cell, after.get(cell)));
        return true;
    }

    /** Whether {@code vertex} is on a side of the box. */
    boolean onBox(Position vertex) {
        Position lower = bounds.get(0);
        Position upper = bounds.get(1);
        boolean onSide = vertex.x() == lower.x() || vertex.x() == upper.x();
        return onSide || vertex.y() == lower.y() || vertex.y() == upper.y();
    }

    /** {@code polygon} with {@code from} at {@code to}, without the edge that may leave with no length. */
    private static List<Position> replaced(List<Position> polygon, Position from, Position to) {
        List<Position> replaced = new ArrayList<>(polygon.size());
        for (Position vertex : polygon) {
            Position at = vertex.equals(from) ? to : vertex;
            if (replaced.isEmpty() || !replaced.getLast().equals(at)) {
                replaced.add(at);
            }
        }
        if (replaced.size() > 1 && replaced.getFirst().equals(replaced.getLast())) {
            replaced.removeLast();
        }
        return replaced;
    }

    /** Gives the cell a new polygon; null takes it away. */
    void set(int cell, List<Position> polygon) {
        unfile(cell);
        cells.set(cell, polygon);
        if (polygon != null) {
            file(cell);
        }
    }

    /**
     * Whether {@code polygon} is convex, counter-clockwise, of some area, its vertices all different. One may lie on
     * the straight line between its neighbours.
     */
    static boolean convex(List<Position> polygon) {
        int size = polygon.size();
        if (size < 3 || Set.copyOf(polygon).size() < size || !(new ConvexOutline(polygon).area() > STRAIGHT)) {
            return false;
        }
        for (int i = 0; i < size; i++) {
            Position before = polygon.get(i);
            Position at = polygon.get((i + 1) % size);
            Position after = polygon.get((i + 2) % size);
            double turn = before.cross(at, after);
            boolean back = turn <= STRAIGHT
                    && (at.x() - before.x()) * (after.x() - at.x()) + (at.y() - before.y()) * (after.y() - at.y()) < 0;
            if (turn < -STRAIGHT || back) {
                return false;
            }
        }
        return true;
    }
}
