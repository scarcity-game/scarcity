package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.ConvexOutline;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Segment;
import com.pessimisticit.scarcity.world.model.Shape;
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
        Shape.BoundingBox box = Shape.BoundingBox.around(polygons.stream().flatMap(List::stream).toList());
        return new PolygonGraph(polygons, new Position(box.minX(), box.minY()), new Position(box.maxX(), box.maxY()),
                false);
    }

    private PolygonGraph(List<List<Position>> polygons, Position lower, Position upper, boolean onBox) {
        this.polygons = List.copyOf(polygons);
        this.centroids = this.polygons.stream().map(PolygonGraph::middle).toList();
        Map<Segment, List<Integer>> holders = holders(this.polygons);
        if (onBox) {
            check(holders, this.polygons, lower, upper);
        }
        this.border = border(holders, this.polygons.size());
        this.minEdge = minEdge(holders);
        this.neighbours = neighbours(holders, this.polygons);
        this.bounds = List.of(lower, upper);
    }

    /**
     * {@link VoronoiCells#centroid}, or the mean of the vertices where that falls outside the polygon: on a sliver, as
     * a seam cuts them ({@link Seam}), rounding can put it anywhere.
     */
    private static Position middle(List<Position> polygon) {
        Position centroid = VoronoiCells.centroid(polygon);
        if (new ConvexOutline(polygon).covers(centroid)) {
            return centroid;
        }
        return new Position(polygon.stream().mapToDouble(Position::x).average().orElseThrow(),
                polygon.stream().mapToDouble(Position::y).average().orElseThrow());
    }

    /** Which cells hold each edge: two for an edge between cells, one for an edge on the box. */
    private static Map<Segment, List<Integer>> holders(List<List<Position>> polygons) {
        Map<Segment, List<Integer>> holders = new HashMap<>();
        for (int c = 0; c < polygons.size(); c++) {
            for (Segment edge : edges(polygons.get(c))) {
                holders.computeIfAbsent(edge, _ -> new ArrayList<>()).add(c);
            }
        }
        return holders;
    }

    /**
     * Throws unless every edge is held by two cells, or by one and on a side of the box. First fault by cell and edge.
     */
    private static void check(Map<Segment, List<Integer>> holders, List<List<Position>> polygons,
            Position lower, Position upper) {
        for (int c = 0; c < polygons.size(); c++) {
            for (Segment edge : edges(polygons.get(c))) {
                List<Integer> cells = holders.get(edge);
                if (cells.size() > 2) {
                    throw new IllegalArgumentException("cells " + cells + " all hold the edge "
                            + edge.from() + " to " + edge.to() + ": an edge is shared by two cells at most");
                }
                if (cells.size() == 1 && !onSide(edge, lower, upper)) {
                    throw new IllegalArgumentException("cell " + c + " has the edge " + edge.from() + " to "
                            + edge.to() + " with no cell across it, inside the box " + lower + " to " + upper
                            + " (a T-junction or a gap)");
                }
            }
        }
    }

    private static boolean onSide(Segment edge, Position lower, Position upper) {
        Position first = edge.from();
        Position second = edge.to();
        boolean onX = first.x() == second.x() && (first.x() == lower.x() || first.x() == upper.x());
        boolean onY = first.y() == second.y() && (first.y() == lower.y() || first.y() == upper.y());
        return onX || onY;
    }

    private static BitSet border(Map<Segment, List<Integer>> holders, int cells) {
        BitSet border = new BitSet(cells);
        holders.values().stream().filter(holder -> holder.size() == 1).forEach(holder -> border.set(holder.getFirst()));
        return border;
    }

    private static double minEdge(Map<Segment, List<Integer>> holders) {
        return holders.entrySet().stream().filter(entry -> entry.getValue().size() > 1)
                .mapToDouble(entry -> entry.getKey().length())
                .min()
                .orElse(Double.POSITIVE_INFINITY);
    }

    private static List<List<Integer>> neighbours(Map<Segment, List<Integer>> holders,
            List<List<Position>> polygons) {
        List<List<Integer>> neighbours = new ArrayList<>(polygons.size());
        for (int c = 0; c < polygons.size(); c++) {
            List<Integer> mine = new ArrayList<>();
            for (Segment edge : edges(polygons.get(c))) {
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

    /** The polygon's edges, each the same way round in both cells that hold it. */
    private static List<Segment> edges(List<Position> polygon) {
        return new ConvexOutline(polygon).edges().stream().map(Segment::undirected).toList();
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
