package com.pessimisticit.scarcity.world.model;

/**
 * The geometry keys of an {@link Entity}: which of cell, radius and polygon it has, and the {@link Shape} they make.
 */
record ShapeKeys(String cell, Double radius, Shape.Polygon polygon) {

    /**
     * Checks that at most one of them is set, and returns where the entity is: its polygon's centroid, else
     * {@code position}.
     */
    Position checked(Position position) {
        if (cell != null) {
            ResourceKind.CELL.requireId(cell);
            if (radius != null || polygon != null) {
                throw new IllegalArgumentException("cell: an entity has a radius, a polygon or a cell, only one");
            }
        }
        if (radius != null && polygon != null) {
            throw new IllegalArgumentException("polygon: an entity has a radius or a polygon, not both");
        }
        return polygon == null ? position : polygon.centroid();
    }

    /**
     * Checks that the entity {@code id} naming {@code cell} may be resolved against {@code wallCell}: it is that cell,
     * and a wall.
     */
    static void checkWall(String id, String cell, Cell wallCell) {
        if (cell == null || !cell.equals(wallCell.id())) {
            throw new IllegalArgumentException("cell: " + id + " names " + cell + ", not " + wallCell.id());
        }
        if (wallCell.kind() != Cell.Kind.WALL) {
            throw new IllegalArgumentException("cell: " + wallCell.id() + " is " + wallCell.kind() + ", not a wall");
        }
    }

    /** See {@link Entity#shape()}. {@code id} names the entity in the error for a wall not resolved. */
    Shape shape(String id, Position position, Shape.Polygon cellPolygon) {
        if (polygon != null) {
            return polygon;
        }
        if (cell != null) {
            if (cellPolygon == null) {
                throw new IllegalStateException("cell: " + id + " isn't resolved against " + cell);
            }
            return cellPolygon;
        }
        if (radius == null) {
            return null;
        }
        if (position == null) {
            throw new IllegalStateException("position: a circle needs a position");
        }
        return new Shape.Circle(position, radius);
    }
}
