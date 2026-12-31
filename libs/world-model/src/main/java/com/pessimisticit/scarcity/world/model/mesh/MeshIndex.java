package com.pessimisticit.scarcity.world.model.mesh;

import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.ConvexOutline;
import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Segment;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The mutable state of a {@link CellMesh}: each cell's kind and outline, every directed edge's
 * owner (an edge's twin is the reverse edge, so the cell across edge a to b owns b to a), the cells
 * at each vertex, and the derived {@code clearance} and {@code width}. Vertices are compared exactly.
 */
final class MeshIndex {

    /** A floor-to-floor edge and its two cells: {@code edge} is as {@code cell} has it. */
    record Opening(String cell, String across, Segment edge) {
    }

    /**
     * What the index knows of one cell by itself.
     *
     * @param version   null for a cell that isn't stored yet
     * @param clearance null for a solid cell, and until it is computed
     * @param floor     null for the area's
     */
    private record IndexedCell(Cell.Kind kind, ConvexOutline outline, Long version, Double clearance, Floor floor) {
    }

    private final SortedMap<String, IndexedCell> cells;
    private final Map<Segment, String> owners;
    private final Map<Position, Set<String>> byVertex;
    /** By {@link Segment#undirected()} edge. */
    private final Map<Segment, Double> widths;

    MeshIndex() {
        this.cells = new TreeMap<>();
        this.owners = new HashMap<>();
        this.byVertex = new HashMap<>();
        this.widths = new HashMap<>();
    }

    /** Adds a cell, owning its edges; throws if another cell owns one of them already (the cells overlap). */
    void add(String id, Cell.Kind kind, List<Position> polygon, Long version) {
        add(id, new IndexedCell(kind, new ConvexOutline(List.copyOf(polygon)), version, null, null));
    }

    private void add(String id, IndexedCell cell) {
        for (Segment edge : cell.outline().edges()) {
            String owner = owners.putIfAbsent(edge, id);
            if (owner != null) {
                throw new IllegalArgumentException("polygon: " + id + " and " + owner + " share the edge "
                        + edge.from() + " to " + edge.to() + " the same way round: they overlap");
            }
            byVertex.computeIfAbsent(edge.from(), vertex -> new HashSet<>()).add(id);
        }
        cells.put(id, cell);
    }

    /** Removes a cell and its edges; the widths stay for the caller to prune. */
    void remove(String id) {
        for (Segment edge : cells.remove(id).outline().edges()) {
            owners.remove(edge);
            Set<String> at = byVertex.get(edge.from());
            at.remove(id);
            if (at.isEmpty()) {
                byVertex.remove(edge.from());
            }
        }
    }

    /** Gives a cell another polygon; its kind, version, clearance and floor stay. */
    void reshape(String id, List<Position> polygon) {
        IndexedCell cell = cells.get(id);
        remove(id);
        add(id, new IndexedCell(cell.kind(), new ConvexOutline(List.copyOf(polygon)), cell.version(),
                cell.clearance(), cell.floor()));
    }

    boolean contains(String id) {
        return cells.containsKey(id);
    }

    /** Every cell's id, ascending. */
    SortedSet<String> ids() {
        return new TreeSet<>(cells.keySet());
    }

    Cell.Kind kind(String id) {
        return cells.get(id).kind();
    }

    void setKind(String id, Cell.Kind kind) {
        cells.computeIfPresent(id,
                (_, cell) -> new IndexedCell(kind, cell.outline(), cell.version(), cell.clearance(), cell.floor()));
    }

    boolean open(String id) {
        return id != null && kind(id).open();
    }

    ConvexOutline outline(String id) {
        return cells.get(id).outline();
    }

    /** The cell's centroid, computed as {@code Cell} computes its position. */
    Position centroid(String id) {
        return outline(id).centroid();
    }

    /** The cell across {@code edge}, as a cell on one side of it has it; null where the tiling ends. */
    String across(Segment edge) {
        return owners.get(edge.reversed());
    }

    /** The cells across its edges, without repeats or nulls. */
    Set<String> edgeNeighbours(String id) {
        Set<String> found = new TreeSet<>();
        for (Segment edge : outline(id).edges()) {
            String other = across(edge);
            if (other != null) {
                found.add(other);
            }
        }
        return found;
    }

    /** The other cells that share a vertex with it (its edge neighbours among them). */
    Set<String> touching(String id) {
        Set<String> found = new TreeSet<>();
        for (Position vertex : outline(id).vertices()) {
            found.addAll(byVertex.get(vertex));
        }
        found.remove(id);
        return found;
    }

    Double clearance(String id) {
        return cells.get(id).clearance();
    }

    /** Null for none. */
    void setClearance(String id, Double clearance) {
        cells.computeIfPresent(id,
                (_, cell) -> new IndexedCell(cell.kind(), cell.outline(), cell.version(), clearance, cell.floor()));
    }

    Floor floor(String id) {
        return cells.get(id).floor();
    }

    /** Null for the area's. */
    void setFloor(String id, Floor floor) {
        cells.computeIfPresent(id,
                (_, cell) -> new IndexedCell(cell.kind(), cell.outline(), cell.version(), cell.clearance(), floor));
    }

    /** The width of {@code edge}, whichever way round it is given; null if it has none. */
    Double width(Segment edge) {
        return widths.get(edge.undirected());
    }

    void setWidth(Segment edge, double value) {
        widths.put(edge.undirected(), value);
    }

    /** Drops the widths of edges that are no longer between two floor cells. */
    void pruneWidths() {
        Set<Segment> live = new HashSet<>();
        openings().forEach(opening -> live.add(opening.edge().undirected()));
        widths.keySet().retainAll(live);
    }

    /** Every floor-to-floor edge once, from the cell with the lower id. */
    List<Opening> openings() {
        List<Opening> found = new ArrayList<>();
        cells.forEach((id, cell) -> {
            if (cell.kind().open()) {
                found.addAll(openingsOf(id));
            }
        });
        return found;
    }

    /** The floor-to-floor edges of a floor cell to a cell with a higher id. */
    List<Opening> openingsOf(String id) {
        List<Opening> found = new ArrayList<>();
        for (Segment edge : outline(id).edges()) {
            String other = across(edge);
            if (open(other) && id.compareTo(other) < 0) {
                found.add(new Opening(id, other, edge));
            }
        }
        return found;
    }

    /** The cell as a resource, its neighbours and derived values as they are now. */
    Cell cell(String id) {
        IndexedCell indexed = cells.get(id);
        boolean open = indexed.kind().open();
        List<Cell.Neighbour> neighbours = new ArrayList<>(indexed.outline().vertices().size());
        for (Segment edge : indexed.outline().edges()) {
            String other = across(edge);
            neighbours.add(new Cell.Neighbour(other, open && open(other) ? width(edge) : null));
        }
        Cell cell = Cell.of(id, indexed.kind(), indexed.outline().vertices(), neighbours,
                open ? indexed.clearance() : null).withFloor(indexed.floor());
        return indexed.version() == null ? cell : cell.withVersion(indexed.version());
    }
}
