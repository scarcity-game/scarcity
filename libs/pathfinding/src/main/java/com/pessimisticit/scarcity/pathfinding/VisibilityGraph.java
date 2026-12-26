package com.pessimisticit.scarcity.pathfinding;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.PriorityQueue;

/**
 * The shortest path of straight legs round the obstacles a {@link Probe} checks against: the
 * waypoints are each obstacle's corners grown by the mover's radius and {@link Pathfinder#MARGIN}
 * ({@link Corners}), a leg joins two when the probe finds it clear, and A* finds the shortest
 * series of legs. Up to n² leg tests for n waypoints, each over every obstacle: for an area with
 * no cells (made before #353), and for mending a leg against the few obstacles near it.
 */
final class VisibilityGraph {

    /** How far inside the clearance of another obstacle still drops a corner, in m: rounding. */
    private static final double SLACK = 1e-6;

    private final Probe probe;

    VisibilityGraph(Probe probe) {
        this.probe = probe;
    }

    /**
     * The waypoints from {@code from} to {@code to}, {@code from} not among them; empty when there
     * is no way. The leg into {@code to} is checked at the mover's own radius when {@code last}.
     */
    Optional<List<Position>> search(Position from, Position to, boolean last) {
        if (from.equals(to)) {
            return Optional.of(List.of());
        }
        List<Position> nodes = nodes(from, to);
        int nodeCount = nodes.size();
        double[] cost = new double[nodeCount];
        Arrays.fill(cost, Double.POSITIVE_INFINITY);
        int[] previous = new int[nodeCount];
        boolean[] closed = new boolean[nodeCount];
        cost[0] = 0.0;
        PriorityQueue<Entry> open = new PriorityQueue<>((left, right) -> Double.compare(left.fCost(), right.fCost()));
        open.add(new Entry(from.distanceTo(to), 0));
        while (!open.isEmpty()) {
            int nodeIndex = open.poll().node();
            if (closed[nodeIndex]) {
                continue;
            }
            if (nodeIndex == 1) {
                return Optional.of(route(nodes, previous));
            }
            closed[nodeIndex] = true;
            relax(nodeIndex, nodes, new Search(cost, previous, closed, open), last);
        }
        return Optional.empty();
    }

    /** The search's state: the cost to each node, the node before it, which are done, and the queue. */
    private record Search(double[] cost, int[] previous, boolean[] closed, PriorityQueue<Entry> open) {
    }

    /** The open queue entry: the f-cost and node index. */
    private record Entry(double fCost, int node) {
    }

    /** Lowers the cost of every node a clear leg from {@code node} reaches more cheaply; node 1 is the target. */
    private void relax(int node, List<Position> nodes, Search search, boolean last) {
        Position to = nodes.get(1);
        for (int v = 1; v < nodes.size(); v++) {
            double newCost = search.cost()[node] + nodes.get(node).distanceTo(nodes.get(v));
            if (!search.closed()[v] && newCost < search.cost()[v]
                    && probe.clear(nodes.get(node), nodes.get(v), last && v == 1)) {
                search.cost()[v] = newCost;
                search.previous()[v] = node;
                search.open().add(new Entry(newCost + nodes.get(v).distanceTo(to), v));
            }
        }
    }

    /**
     * {@code from} (0), {@code to} (1), then every obstacle's corners, by entity id, except those
     * within the clearance of another obstacle. Walls that meet (one per cell, #234) put a corner
     * at every shared vertex along a straight run, each exactly the clearance from the next wall;
     * a path never bends there, and a corner inside another obstacle is never reached.
     */
    private List<Position> nodes(Position from, Position to) {
        List<Entity> obstacles = Pathfinder.obstacles(probe.entities(), probe.moverId()).toList();
        List<Position> nodes = new ArrayList<>();
        nodes.add(from);
        nodes.add(to);
        for (Entity obstacle : obstacles) {
            for (Position corner : new Corners(obstacle.shape()).around(probe.radius() + Pathfinder.MARGIN)) {
                if (clearOfOthers(corner, obstacle, obstacles)) {
                    nodes.add(corner);
                }
            }
        }
        return nodes;
    }

    /**
     * Whether {@code position} is more than the clearance (plus {@link #SLACK}) from every obstacle but
     * {@code own}. A point is within reach of a convex shape exactly when moving toward the
     * shape's centre closes on it at once.
     */
    private boolean clearOfOthers(Position position, Entity own, List<Entity> obstacles) {
        double reach = probe.radius() + Pathfinder.MARGIN + SLACK;
        for (Entity obstacle : obstacles) {
            if (obstacle == own) {
                continue;
            }
            Position centre = obstacle.position();
            double dx = centre.x() - position.x();
            double dy = centre.y() - position.y();
            if (dx == 0.0 && dy == 0.0 || obstacle.shape().contact(position, dx, dy, reach) <= 0.0) {
                return false;
            }
        }
        return true;
    }

    private static List<Position> route(List<Position> nodes, int[] previous) {
        List<Position> route = new ArrayList<>();
        for (int v = 1; v != 0; v = previous[v]) {
            route.add(nodes.get(v));
        }
        Collections.reverse(route);
        return List.copyOf(route);
    }
}
