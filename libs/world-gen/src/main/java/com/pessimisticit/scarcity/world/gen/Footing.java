package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Deque;
import java.util.List;

/**
 * Where a disc could go in a {@link CellGraph} that is still all rock (#423), and what must be opened to let it:
 * a {@link Step} from a cell to its neighbour opens every cell nearer than {@code need} to the line between their
 * centroids, which is what {@link Navigation} asks of two joined cells. So the cells of any chain of steps are one
 * of its regions, on any tiling, and stay so whatever else is opened. Nothing here is drawn.
 *
 * <p>A step that would open a border cell doesn't exist, nor one whose line doesn't cross the edge the two cells
 * share (between thin Voronoi cells it can cut through a third): controllers plan through that edge
 * (docs/areas.md, "Cells"). Only the biggest group of cells joined by steps is kept.
 */
final class Footing {

    /** A step to the neighbour {@code to}, and the cells it opens: joined edge to edge, both ends among them. */
    record Step(int to, List<Integer> opens) {
    }

    private final CellGraph graph;
    private final List<List<Step>> steps;
    /** Per cell, the cells to open for stairs on it; empty where they can't be. */
    private final List<List<Integer>> landings;
    private final List<Integer> stairs;
    private final double area;

    /** The steps of a disc of radius {@code need}, and the landings of stairs {@code stairsClear} from every wall. */
    Footing(CellGraph graph, double need, double stairsClear) {
        this.graph = graph;
        this.steps = steps(need);
        this.landings = new ArrayList<>();
        BitSet group = biggestGroup();
        BitSet openable = new BitSet(graph.size());
        for (int cell = 0; cell < graph.size(); cell++) {
            landings.add(group.get(cell) ? landing(cell, Math.max(need, stairsClear)) : List.of());
            landings.get(cell).forEach(openable::set);
            if (group.get(cell)) {
                steps.get(cell).forEach(step -> step.opens().forEach(openable::set));
            }
        }
        this.stairs = group.stream().filter(this::holdsStairs).boxed().toList();
        this.area = openable.stream().mapToDouble(this::area).sum();
    }

    /** The steps from {@code cell}, in its neighbours' order. */
    List<Step> steps(int cell) {
        return steps.get(cell);
    }

    /** The cells stairs can be on, each a chain of steps from any other. */
    List<Integer> stairs() {
        return stairs;
    }

    boolean holdsStairs(int cell) {
        return !landings.get(cell).isEmpty();
    }

    /** The cells to open for stairs on {@code cell}. */
    List<Integer> landing(int cell) {
        return landings.get(cell);
    }

    /** The area of every cell the steps and landings could open, in square metres. */
    double area() {
        return area;
    }

    double area(int cell) {
        return Chambers.area(graph.polygon(cell));
    }

    /** The cells a search takes in. */
    @FunctionalInterface
    interface Within {
        boolean holds(int cell);
    }

    private List<List<Step>> steps(double need) {
        List<List<Step>> found = new ArrayList<>();
        for (int cell = 0; cell < graph.size(); cell++) {
            found.add(new ArrayList<>());
        }
        for (int cell = 0; cell < graph.size(); cell++) {
            for (int next : graph.neighbours(cell)) {
                Segment way = new Segment(graph.centroid(cell), graph.centroid(next));
                if (next > cell && throughSharedEdge(cell, next, way)) {
                    List<Integer> opens = inside(cell,
                            near -> near == next || way.distanceTo(graph.polygon(near)) < need);
                    if (!opens.isEmpty()) {
                        found.get(cell).add(new Step(next, opens));
                        found.get(next).add(new Step(cell, opens));
                    }
                }
            }
        }
        return found;
    }

    /** Whether {@code way}, between two neighbours' centroids, crosses the edge they share. */
    private boolean throughSharedEdge(int cell, int next, Segment way) {
        List<Position> other = graph.polygon(next);
        return edges(cell).stream()
                .filter(edge -> other.contains(edge.from()) && other.contains(edge.to())).anyMatch(way::crosses);
    }

    private List<Segment> edges(int cell) {
        List<Position> polygon = graph.polygon(cell);
        List<Segment> edges = new ArrayList<>();
        for (int i = 0; i < polygon.size(); i++) {
            edges.add(new Segment(polygon.get(i), polygon.get((i + 1) % polygon.size())));
        }
        return edges;
    }

    private List<Integer> landing(int cell, double clear) {
        Position centre = graph.centroid(cell);
        return inside(cell, near -> edges(near).stream().anyMatch(edge -> edge.distanceTo(centre) < clear));
    }

    /** {@link #flood}, or none if a border cell is among its cells. */
    private List<Integer> inside(int start, Within within) {
        List<Integer> cells = flood(start, within);
        return cells.stream().anyMatch(graph::onBorder) ? List.of() : cells;
    }

    /** {@code start} and the few cells round it that are {@code within}, found from cell to neighbour. */
    List<Integer> flood(int start, Within within) {
        List<Integer> cells = new ArrayList<>(List.of(start));
        for (int i = 0; i < cells.size(); i++) {
            for (int next : graph.neighbours(cells.get(i))) {
                if (!cells.contains(next) && within.holds(next)) {
                    cells.add(next);
                }
            }
        }
        return List.copyOf(cells);
    }

    /** The most cells joined by steps (the first such group, on a tie). */
    private BitSet biggestGroup() {
        BitSet seen = new BitSet(graph.size());
        BitSet biggest = new BitSet();
        for (int cell = 0; cell < graph.size(); cell++) {
            if (!seen.get(cell)) {
                BitSet group = group(cell);
                seen.or(group);
                if (group.cardinality() > biggest.cardinality()) {
                    biggest = group;
                }
            }
        }
        return biggest;
    }

    private BitSet group(int start) {
        BitSet group = new BitSet(graph.size());
        Deque<Integer> queue = new ArrayDeque<>(List.of(start));
        group.set(start);
        while (!queue.isEmpty()) {
            for (Step step : steps.get(queue.poll())) {
                if (!group.get(step.to())) {
                    group.set(step.to());
                    queue.add(step.to());
                }
            }
        }
        return group;
    }
}
