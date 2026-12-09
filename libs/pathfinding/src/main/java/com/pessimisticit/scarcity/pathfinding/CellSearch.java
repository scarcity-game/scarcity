package com.pessimisticit.scarcity.pathfinding;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * A* over floor cells (docs/resources.md, "Cells", "Passable"), from the mover's cell to the
 * target's, expanding at most {@link Pathfinder.Settings#budget} cells. A mover of radius
 * {@code r} crosses from cell A to B when {@code r + TIGHT <= clearance} of both and {@code 2(r + TIGHT) <= width}
 * of their edge (the least {@link Erosion} can cut it to; a cell whose centroid is closer to walls
 * than that may be narrower across, corner to corner, than a leg can pass); the start and goal
 * cells are exempt from the clearance test, as the mover is in one and the target is in the other. The cost of a crossing is the distance from A's point
 * through the edge's midpoint to B's, where a cell's point is its centroid, the mover's position
 * in the start cell and the target in the goal cell; the heuristic is the straight line to the
 * target. A cell other movers are in costs more; within {@link Pathfinder.Settings#near} cells of
 * the start it isn't entered at all.
 */
final class CellSearch {

    /** The cells from start to goal, and the opening (index into the graph's arrays) into each but the first. */
    record Corridor(int[] cells, int[] links) {
    }

    private final FloorGraph graph;
    private final double radius;
    private final Pathfinder.Settings settings;
    private final int[] occupants;
    private final List<Integer> refused;
    private int expanded;

    CellSearch(FloorGraph graph, double radius, Pathfinder.Settings settings, int[] occupants) {
        this.graph = graph;
        this.radius = radius;
        this.settings = settings;
        this.occupants = occupants;
        this.refused = new ArrayList<>();
    }

    /** The cells left out because others were in them near the start, in the order they were refused. */
    List<Integer> refused() {
        return refused;
    }

    /** How many cells the last search expanded. */
    int expanded() {
        return expanded;
    }

    Optional<Corridor> search(int start, int goal, Position from, Position to) {
        int size = graph.size();
        double[] cost = new double[size];
        double[] estimate = new double[size];
        int[] previous = new int[size];
        int[] via = new int[size];
        int[] hops = new int[size];
        boolean[] closed = new boolean[size];
        Arrays.fill(cost, Double.POSITIVE_INFINITY);
        IntHeap open = new IntHeap(estimate);
        cost[start] = 0.0;
        estimate[start] = from.distanceTo(to);
        previous[start] = -1;
        open.push(start);
        expanded = 0;
        while (!open.isEmpty()) {
            int current = open.pop();
            if (current == goal) {
                return Optional.of(corridor(goal, previous, via));
            }
            if (expanded == settings.budget()) {
                return Optional.empty();
            }
            expanded++;
            closed[current] = true;
            Position at = point(current, start, goal, from, to);
            for (int link = graph.first[current]; link < graph.first[current + 1]; link++) {
                int neighbor = graph.to[link];
                if (closed[neighbor] || !passable(link, neighbor, goal) || refuse(neighbor, goal, hops[current] + 1)) {
                    continue;
                }
                Position mid = Geometry.midpoint(graph.left[link], graph.right[link]);
                Position next = point(neighbor, start, goal, from, to);
                double newCost = cost[current] + at.distanceTo(mid) + mid.distanceTo(next) + penalty(neighbor);
                if (newCost < cost[neighbor]) {
                    cost[neighbor] = newCost;
                    estimate[neighbor] = newCost + next.distanceTo(to);
                    previous[neighbor] = current;
                    via[neighbor] = link;
                    hops[neighbor] = hops[current] + 1;
                    open.push(neighbor);
                }
            }
        }
        return Optional.empty();
    }

    private Position point(int cell, int start, int goal, Position from, Position to) {
        if (cell == start) {
            return from;
        }
        return cell == goal ? to : graph.centroids.get(cell);
    }

    private boolean passable(int link, int cell, int goal) {
        double least = radius + Pathfinder.TIGHT;
        return 2 * least <= graph.width[link] && (cell == goal || least <= graph.clearance[cell]);
    }

    private boolean refuse(int cell, int goal, int hop) {
        if (occupants[cell] == 0 || cell == goal || hop > settings.near()) {
            return false;
        }
        refused.add(cell);
        return true;
    }

    private double penalty(int cell) {
        return occupants[cell] * settings.crowding();
    }

    private static Corridor corridor(int goal, int[] previous, int[] via) {
        List<Integer> cells = new ArrayList<>();
        for (int c = goal; c >= 0; c = previous[c]) {
            cells.add(c);
        }
        int[] ordered = new int[cells.size()];
        int[] links = new int[cells.size() - 1];
        for (int i = 0; i < ordered.length; i++) {
            ordered[i] = cells.get(cells.size() - 1 - i);
            if (i > 0) {
                links[i - 1] = via[ordered[i]];
            }
        }
        return new Corridor(ordered, links);
    }
}
