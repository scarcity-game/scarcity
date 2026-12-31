package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.ArrayList;
import java.util.List;

/**
 * One convex piece of an area's floor plan (docs/areas.md, "Cells"): {@code floor},
 * {@code wall} or {@code rock}, its {@code polygon}, one {@code neighbours} entry per edge, and for
 * a floor cell its {@code clearance}. A {@code wall} entity names its wall cell and takes its shape
 * from it. Cells change together, so they are made and changed by
 * {@code com.pessimisticit.scarcity.world.model.mesh.CellMesh}, which keeps them a tiling.
 */
@StoredResource
@JsonPropertyOrder({"resourceKind", "id", "version", "children", "kind", "polygon", "position", "neighbours",
        "clearance", "floor"})
public final class Cell extends Resource {

    /** What a cell is: open floor, solid rock touching floor (a wall names it), or solid rock touching none. */
    public enum Kind implements WireNamed {
        @JsonProperty("floor") FLOOR,
        @JsonProperty("wall") WALL,
        @JsonProperty("rock") ROCK;

        /** Whether movers can be in it. */
        public boolean open() {
            return this == FLOOR;
        }
    }

    /**
     * The cell across one edge (null where the tiling ends) and, between two floor cells, the
     * edge's {@code width}: the widest disc that can cross it somewhere.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Neighbour(String cell, Double width) {
        public Neighbour {
            if (cell != null) {
                ResourceKind.CELL.requireId(cell);
            }
            if (width != null) {
                Check.of("width").nonNegative(width);
                if (cell == null) {
                    throw new IllegalArgumentException("width: only between two cells");
                }
            }
        }
    }

    private Kind kind;
    private Shape.Polygon polygon;
    private Position position;
    private List<Neighbour> neighbours;
    private Double clearance;
    private Floor floor;

    /** For Jackson. */
    private Cell() {
    }

    /**
     * A cell with these values, checked: {@code neighbours} one per edge (entry {@code i} the edge
     * from vertex {@code i} to the next), {@code clearance} for a floor cell only, widths only
     * between floor cells is the mesh's to keep.
     */
    public static Cell of(String id, Kind kind, List<Position> polygon, List<Neighbour> neighbours, Double clearance) {
        Cell cell = new Cell();
        cell.kind = kind;
        cell.polygon = polygon == null ? null : new Shape.Polygon(polygon);
        cell.neighbours = neighbours == null ? null : new ArrayList<>(neighbours);
        cell.clearance = clearance;
        cell.validate();
        return id == null ? cell : cell.withId(id);
    }

    @Override
    public ResourceKind resourceKind() {
        return ResourceKind.CELL;
    }

    public Kind kind() {
        return kind;
    }

    /**
     * The outline in area coordinates, counter-clockwise and convex; a vertex may lie on the line between its
     * neighbours.
     */
    public List<Position> polygon() {
        return polygon.vertices();
    }

    /** The {@link #polygon} as a shape. */
    public Shape.Polygon shape() {
        return polygon;
    }

    /** The polygon's centroid. */
    public Position position() {
        return position;
    }

    /** One per edge, in the polygon's order. */
    public List<Neighbour> neighbours() {
        return neighbours;
    }

    /**
     * Floor cells only: metres from the centroid to the nearest non-floor cell, or the tiling's end; null otherwise.
     */
    public Double clearance() {
        return clearance;
    }

    /** What this cell's floor is made of when it isn't the area's ({@link Area#floor}); null otherwise. */
    public Floor floor() {
        return floor;
    }

    /** The same cell with this {@link #floor}, or with the area's when null. */
    public Cell withFloor(Floor newFloor) {
        Cell copy = copy();
        copy.floor = newFloor;
        return copy;
    }

    /** The enclosed area, in square metres. */
    public double area() {
        return polygon.area();
    }

    /** Metres from {@code point} to the cell's polygon: 0 inside it or on its edge. */
    public double distanceTo(Position point) {
        return new ConvexOutline(polygon.vertices()).distance(point);
    }

    /** The same cell with its version kept and these values, for the mesh. */
    public Cell with(Kind newKind, List<Position> newPolygon, List<Neighbour> newNeighbours, Double newClearance) {
        Cell copy = copy();
        copy.kind = newKind;
        copy.polygon = new Shape.Polygon(newPolygon);
        copy.neighbours = new ArrayList<>(newNeighbours);
        copy.clearance = newClearance;
        copy.validate();
        return copy;
    }

    @Override
    protected void validate() {
        super.validate();
        Check.of("kind").required(kind);
        Check.of("polygon").required(polygon);
        position = polygon.centroid();
        Check.of("neighbours").required(neighbours);
        int edges = polygon.vertices().size();
        if (neighbours.size() != edges) {
            throw new IllegalArgumentException("neighbours: one per edge, " + edges + ", got " + neighbours.size());
        }
        neighbours.forEach(neighbour -> Check.of("neighbours").required(neighbour));
        neighbours = List.copyOf(neighbours);
        if (kind.open()) {
            Check.of("clearance").required(clearance);
            Check.of("clearance").nonNegative(clearance);
        } else if (clearance != null) {
            throw new IllegalArgumentException("clearance: only a floor cell has one");
        }
    }
}
