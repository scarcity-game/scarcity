package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.HashSet;
import java.util.List;

/**
 * An entity's shape (docs/areas.md, "Shapes"): a circle or a convex polygon,
 * derived from the flat keys {@code radius} and {@code polygon} by
 * {@link Entity#shape()}. Rules ask the shape and never test which one it is.
 */
public sealed interface Shape {

    /**
     * The first time a point at {@code point}, moving by {@code velocity} per unit of time
     * relative to the shape, comes within {@code reach} of it ({@link Sweep}): 0 if it is there
     * already and closing, infinity if it never does.
     */
    double contact(Position point, Vector velocity, double reach);

    /**
     * The {@code distance} of a {@code contact} log entry with a mover of {@code moverRadius}: the
     * sum of the radii, or the mover's radius for a polygon.
     */
    double contactDistance(double moverRadius);

    /** The smallest axis-aligned box that holds the shape. */
    BoundingBox boundingBox();

    /** Half the diagonal of the bounding box: as far as the shape reaches from its centre, or more. */
    default double extent() {
        BoundingBox box = boundingBox();
        return Math.hypot(box.width(), box.height()) / 2;
    }

    /** An axis-aligned box, in area coordinates. */
    record BoundingBox(double minX, double minY, double maxX, double maxY) {

        public BoundingBox {
            Check.of("minX").finite(minX);
            Check.of("minY").finite(minY);
            Check.of("maxX").finite(maxX);
            Check.of("maxY").finite(maxY);
        }

        /** The smallest box that holds every one of {@code points}. */
        public static BoundingBox around(List<Position> points) {
            double minX = Double.POSITIVE_INFINITY;
            double minY = Double.POSITIVE_INFINITY;
            double maxX = Double.NEGATIVE_INFINITY;
            double maxY = Double.NEGATIVE_INFINITY;
            for (Position point : points) {
                minX = Math.min(minX, point.x());
                minY = Math.min(minY, point.y());
                maxX = Math.max(maxX, point.x());
                maxY = Math.max(maxY, point.y());
            }
            return new BoundingBox(minX, minY, maxX, maxY);
        }

        public double width() {
            return maxX - minX;
        }

        public double height() {
            return maxY - minY;
        }
    }

    /** A disc of {@code radius} metres around {@code position}. */
    record Circle(Position position, double radius) implements Shape {

        public Circle {
            Check.of("position").required(position);
            Check.of("radius").positive(radius);
        }

        @Override
        public double contact(Position point, Vector velocity, double reach) {
            return new Sweep(point, velocity, radius + reach).circle(position);
        }

        @Override
        public double contactDistance(double moverRadius) {
            return radius + moverRadius;
        }

        @Override
        public BoundingBox boundingBox() {
            return new BoundingBox(position.x() - radius, position.y() - radius,
                    position.x() + radius, position.y() + radius);
        }
    }

    /**
     * A convex polygon in area coordinates, checked once, here: 3 or more vertices, no two equal,
     * convex, counter-clockwise. In JSON it is the plain list of its vertices.
     */
    record Polygon(List<Position> vertices) implements Shape {

        /**
         * How far, in metres, a vertex may lie right of an edge's line and still count as on it: a
         * vertex put on an edge when a neighbouring cell is split is computed, and may miss the line by
         * a rounding error (docs/areas.md, "Cells").
         */
        private static final double TOLERANCE = 1e-9;

        /**
         * The length, in metres, an edge counts as at least when a vertex is checked against it: the direction of a
         * shorter one, as between two crossings nearly on top of each other on a seam between tilings, is rounding.
         */
        private static final double LEAST_EDGE = 1e-3;

        /**
         * Throws {@link IllegalArgumentException} naming {@code polygon} if the vertices are not a convex
         * counter-clockwise polygon.
         */
        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public Polygon {
            Check.of("polygon").required(vertices);
            if (vertices.size() < 3) {
                throw new IllegalArgumentException("polygon: needs 3 or more vertices, got " + vertices.size());
            }
            vertices.forEach(vertex -> Check.of("polygon").required(vertex));
            vertices = List.copyOf(vertices);
            if (new HashSet<>(vertices).size() != vertices.size()) {
                throw new IllegalArgumentException("polygon: no two vertices may be equal");
            }
            ConvexOutline outline = new ConvexOutline(vertices);
            if (!(outline.area() > 0.0)) {
                throw new IllegalArgumentException("polygon: must be counter-clockwise and enclose an area");
            }
            for (int i = 0; i < vertices.size(); i++) {
                requireAllLeft(vertices, outline.edge(i));
            }
        }

        @Override
        @JsonValue
        public List<Position> vertices() {
            return vertices;
        }

        /** The enclosed area, in square metres. */
        public double area() {
            return new ConvexOutline(vertices).area();
        }

        /** The centre of mass of the enclosed area. */
        public Position centroid() {
            return new ConvexOutline(vertices).centroid();
        }

        /** Every vertex is on the left of, or on, {@code edge}: that is convex and counter-clockwise. */
        private static void requireAllLeft(List<Position> vertices, Segment edge) {
            for (Position other : vertices) {
                if (edge.from().cross(edge.to(), other) < -TOLERANCE * Math.max(edge.length(), LEAST_EDGE)) {
                    throw new IllegalArgumentException(
                            "polygon: must be convex and counter-clockwise; vertex " + other
                                    + " is right of the edge " + edge.from() + " to " + edge.to());
                }
            }
        }

        @Override
        public double contact(Position point, Vector velocity, double reach) {
            return new Sweep(point, velocity, reach).polygon(vertices);
        }

        @Override
        public double contactDistance(double moverRadius) {
            return moverRadius;
        }

        @Override
        public BoundingBox boundingBox() {
            return BoundingBox.around(vertices);
        }
    }
}
