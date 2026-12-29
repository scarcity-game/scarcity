package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A {@link CellGraph} from its polygons alone: what any tessellation made of polygons that meet
 * edge to edge needs. Each polygon is convex and counter-clockwise, and cells that meet hold equal
 * {@link Position}s at their shared vertices, so an edge between two cells is the same in both
 * (no T-junction). {@code neighbours} share an edge, not only a vertex; a cell with an edge no
 * other cell shares is {@code onBorder}; centroids are {@link VoronoiCells#centroid}'s.
 *
 * <p>The constructor checks the tiling: every edge is held by exactly two cells, or by one and lies
 * along a side of the box (the side's coordinate exactly), else it throws
 * {@link IllegalArgumentException} naming the cell and the edge's endpoints. A T-junction, a gap
 * and a vertex that is nearly but not exactly shared all fail it.
 */
class PolygonGraph implements CellGraph {

    private final List<List<Position>> polygons;
    private final List<Position> centroids;
    private final List<List<Integer>> neighbours;
    private final BitSet border;
    private final double minEdge;
    private final List<Position> bounds;
    /** {@link #touching(int)} of each cell, worked out when first asked for: not every generator asks. */
    private List<List<Integer>> touching;

    /** The graph of {@code polygons}, within the box from {@code lower} to {@code upper}. */
    PolygonGraph(List<List<Position>> polygons, Position lower, Position upper) {
        this(polygons, lower, upper, true);
    }

    /**
     * Some of the cells of a tiling that was checked (#387, {@link Outline}): an edge held by one
     * cell is on the part's edge, anywhere. The bounds are the box round the polygons.
     */
    static PolygonGraph part(List<List<Position>> polygons) {
        double[] box = {Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY,
            Double.NEGATIVE_INFINITY};
        for (List<Position> polygon : polygons) {
            for (Position p : polygon) {
                box[0] = Math.min(box[0], p.x());
                box[1] = Math.min(box[1], p.y());
                box[2] = Math.max(box[2], p.x());
                box[3] = Math.max(box[3], p.y());
            }
        }
        return new PolygonGraph(polygons, new Position(box[0], box[1]), new Position(box[2], box[3]), false);
    }

    private PolygonGraph(List<List<Position>> polygons, Position lower, Position upper, boolean onBox) {
        this.polygons = List.copyOf(polygons);
        this.centroids = this.polygons.stream().map(VoronoiCells::centroid).toList();
        Map<List<Position>, List<Integer>> holders = holders(this.polygons);
        if (onBox) {
            check(holders, this.polygons, lower, upper);
        }
        this.border = border(holders, this.polygons.size());
        this.minEdge = minEdge(holders);
        this.neighbours = neighbours(holders, this.polygons);
        this.bounds = List.of(lower, upper);
    }

    /** Which cells hold each edge: two for an edge between cells, one for an edge on the box. */
    private static Map<List<Position>, List<Integer>> holders(List<List<Position>> polygons) {
        Map<List<Position>, List<Integer>> holders = new HashMap<>();
        for (int c = 0; c < polygons.size(); c++) {
            for (List<Position> edge : edges(polygons.get(c))) {
                holders.computeIfAbsent(edge, _ -> new ArrayList<>()).add(c);
            }
        }
        return holders;
    }

    /**
     * Throws unless every edge is held by two cells, or by one and on a side of the box. First fault by cell and edge.
     */
    private static void check(Map<List<Position>, List<Integer>> holders, List<List<Position>> polygons,
            Position lower, Position upper) {
        for (int c = 0; c < polygons.size(); c++) {
            for (List<Position> edge : edges(polygons.get(c))) {
                List<Integer> cells = holders.get(edge);
                if (cells.size() > 2) {
                    throw new IllegalArgumentException("cells " + cells + " all hold the edge "
                            + edge.get(0) + " to " + edge.get(1) + ": an edge is shared by two cells at most");
                }
                if (cells.size() == 1 && !onSide(edge, lower, upper)) {
                    throw new IllegalArgumentException("cell " + c + " has the edge " + edge.get(0) + " to "
                            + edge.get(1) + " with no cell across it, inside the box " + lower + " to " + upper
                            + " (a T-junction or a gap)");
                }
            }
        }
    }

    private static boolean onSide(List<Position> edge, Position lower, Position upper) {
        Position first = edge.get(0);
        Position second = edge.get(1);
        boolean onX = first.x() == second.x() && (first.x() == lower.x() || first.x() == upper.x());
        boolean onY = first.y() == second.y() && (first.y() == lower.y() || first.y() == upper.y());
        return onX || onY;
    }

    private static BitSet border(Map<List<Position>, List<Integer>> holders, int cells) {
        BitSet border = new BitSet(cells);
        holders.values().stream().filter(holder -> holder.size() == 1).forEach(holder -> border.set(holder.getFirst()));
        return border;
    }

    private static double minEdge(Map<List<Position>, List<Integer>> holders) {
        return holders.entrySet().stream().filter(entry -> entry.getValue().size() > 1)
                .mapToDouble(entry -> entry.getKey().get(0).distanceTo(entry.getKey().get(1)))
                .min()
                .orElse(Double.POSITIVE_INFINITY);
    }

    private static List<List<Integer>> neighbours(Map<List<Position>, List<Integer>> holders,
            List<List<Position>> polygons) {
        List<List<Integer>> neighbours = new ArrayList<>(polygons.size());
        for (int c = 0; c < polygons.size(); c++) {
            List<Integer> mine = new ArrayList<>();
            for (List<Position> edge : edges(polygons.get(c))) {
                for (int other : holders.get(edge)) {
                    if (other != c) {
                        mine.add(other);
                    }
                }
            }
            neighbours.add(mine);
        }
        return neighbours;
    }

    /** The polygon's edges as unordered pairs (the lower vertex first, by x then y). */
    private static List<List<Position>> edges(List<Position> polygon) {
        List<List<Position>> edges = new ArrayList<>(polygon.size());
        for (int k = 0; k < polygon.size(); k++) {
            Position current = polygon.get(k);
            Position next = polygon.get((k + 1) % polygon.size());
            boolean currentFirst = current.x() < next.x() || (current.x() == next.x() && current.y() < next.y());
            edges.add(currentFirst ? List.of(current, next) : List.of(next, current));
        }
        return edges;
    }

    @Override
    public int size() {
        return polygons.size();
    }

    @Override
    public List<Position> polygon(int cell) {
        return polygons.get(cell);
    }

    @Override
    public Position centroid(int cell) {
        return centroids.get(cell);
    }

    @Override
    public List<Integer> neighbours(int cell) {
        return neighbours.get(cell);
    }

    @Override
    public List<Integer> touching(int cell) {
        if (touching == null) {
            touching = touchingEach();
        }
        return touching.get(cell);
    }

    private List<List<Integer>> touchingEach() {
        Map<Position, List<Integer>> at = new HashMap<>();
        for (int cell = 0; cell < polygons.size(); cell++) {
            for (Position vertex : polygons.get(cell)) {
                at.computeIfAbsent(vertex, _ -> new ArrayList<>()).add(cell);
            }
        }
        List<List<Integer>> touchingEach = new ArrayList<>(polygons.size());
        for (int cell = 0; cell < polygons.size(); cell++) {
            int self = cell;
            touchingEach.add(polygons.get(cell).stream().flatMap(vertex -> at.get(vertex).stream())
                    .filter(other -> other != self).distinct().sorted().toList());
        }
        return touchingEach;
    }

    @Override
    public boolean onBorder(int cell) {
        return border.get(cell);
    }

    @Override
    public double minEdge() {
        return minEdge;
    }

    @Override
    public List<Position> bounds() {
        return bounds;
    }
}
