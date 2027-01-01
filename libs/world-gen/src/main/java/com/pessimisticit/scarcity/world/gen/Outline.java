package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The shape of an area inside its {@code width} by {@code height} box from (0, 0) (#387): a
 * simple polygon, counter-clockwise, convex or not. {@link WorldGen#make} keeps the cells whose
 * centroid is inside it; the solid cells along its edge are the area's outer walls
 * ({@link Layout#outer()}), which nothing can dig through.
 */
public interface Outline {

    /** Its name in an area's log ({@code outline.type}). */
    String type();

    /** Its settings as an area's log gives them ({@code outline.params}). */
    Map<String, Object> params();

    /**
     * The polygon in the box, any choice drawn from {@code chance}; null for the whole box,
     * which keeps every cell and so leaves a tessellation as it is.
     */
    List<Position> draw(double width, double height, Chance chance);

    /** The least share of the box it may cover, for sizing what a generator asks of the cells left: 1 for the box. */
    default double leastShare() {
        return 1.0;
    }

    /** The whole box: what every area was before outlines. */
    record Box() implements Outline {

        @Override
        public String type() {
            return "box";
        }

        @Override
        public Map<String, Object> params() {
            return Map.of();
        }

        @Override
        public List<Position> draw(double width, double height, Chance chance) {
            return null;
        }
    }

    /**
     * A regular polygon of {@code [minSides, maxSides]} sides (a uniform index), standing
     * on a flat side and stretched to fill the box: its leftmost, rightmost, lowest and highest points touch the
     * box's edges, so it is regular up to the box's aspect. Four sides is the whole box (null, as {@link Box}).
     */
    record Polygon(int minSides, int maxSides) implements Outline {

        /** Triangles to octagons; one in six is the box. */
        public static final Polygon DEFAULT = new Polygon(3, 8);

        public Polygon {
            if (minSides < 3 || maxSides < minSides) {
                throw new IllegalArgumentException("polygon: need 3 <= minSides <= maxSides");
            }
        }

        @Override
        public String type() {
            return "polygon";
        }

        @Override
        public Map<String, Object> params() {
            return Params.start().put("minSides", minSides).put("maxSides", maxSides).toMap();
        }

        /** The least share of its box any of its polygons covers: a half, for the triangle. */
        @Override
        public double leastShare() {
            double least = 1.0;
            for (int sides = minSides; sides <= maxSides; sides++) {
                least = Math.min(least, share(sides));
            }
            return least;
        }

        @Override
        public List<Position> draw(double width, double height, Chance chance) {
            int sides = minSides + chance.index(maxSides - minSides + 1);
            return sides == 4 ? null : stretched(sides, width, height);
        }

        /** The upright {@code sideCount}-gon stretched to the box, counter-clockwise from the right end of its base. */
        static List<Position> stretched(int sideCount, double width, double height) {
            List<Position> unit = upright(sideCount);
            double minX = unit.stream().mapToDouble(Position::x).min().orElseThrow();
            double maxX = unit.stream().mapToDouble(Position::x).max().orElseThrow();
            double minY = unit.stream().mapToDouble(Position::y).min().orElseThrow();
            double maxY = unit.stream().mapToDouble(Position::y).max().orElseThrow();
            List<Position> polygon = new ArrayList<>(sideCount);
            for (Position p : unit) {
                polygon.add(new Position(width * (p.x() - minX) / (maxX - minX),
                        height * (p.y() - minY) / (maxY - minY)));
            }
            return polygon;
        }

        /** A regular {@code sideCount}-gon on the unit circle with a flat side at the bottom, counter-clockwise. */
        private static List<Position> upright(int sideCount) {
            List<Position> unit = new ArrayList<>(sideCount);
            for (int i = 0; i < sideCount; i++) {
                double angle = -Math.PI / 2 + Math.PI / sideCount + 2 * Math.PI * i / sideCount;
                unit.add(new Position(Math.cos(angle), Math.sin(angle)));
            }
            return unit;
        }

        /** The share of its box the stretched {@code sideCount}-gon covers (stretching keeps it). */
        private static double share(int sideCount) {
            List<Position> unit = upright(sideCount);
            double width = unit.stream().mapToDouble(Position::x).max().orElseThrow()
                    - unit.stream().mapToDouble(Position::x).min().orElseThrow();
            double height = unit.stream().mapToDouble(Position::y).max().orElseThrow()
                    - unit.stream().mapToDouble(Position::y).min().orElseThrow();
            return 0.5 * sideCount * Math.sin(2 * Math.PI / sideCount) / (width * height);
        }
    }

    /**
     * A star-shaped polygon round the box's middle: {@code [minVertices, maxVertices]} vertices
     * (a uniform index), the {@code i}-th at the angle {@code 2π (i + jitter) / n}, its
     * jitter uniform in {@code [-JITTER, JITTER]}, and at
     * {@code reach} times the distance to the box's edge that way, {@code reach} uniform in
     * {@code [minReach, 1]}. The angles rise, so the polygon is
     * simple; its vertices reach out unevenly, so it is mostly not convex.
     */
    record Star(int minVertices, int maxVertices, double minReach) implements Outline {

        /** How far a vertex's angle may move from even spacing, in steps: under half, so the angles rise. */
        public static final double JITTER = 0.3;

        public static final Star DEFAULT = new Star(5, 12, 0.6);

        public Star {
            if (minVertices < 3 || maxVertices < minVertices) {
                throw new IllegalArgumentException("star: need 3 <= minVertices <= maxVertices");
            }
            if (!(minReach > 0.0) || minReach > 1.0) {
                throw new IllegalArgumentException("star: need 0 < minReach <= 1, got " + minReach);
            }
        }

        @Override
        public String type() {
            return "star";
        }

        /**
         * {@code minReach²} of the share of the box a polygon with its vertices on the box's edge
         * covers, which is at least a half: every vertex as near the middle as it may be.
         */
        @Override
        public double leastShare() {
            return 0.5 * minReach * minReach;
        }

        @Override
        public Map<String, Object> params() {
            return Params.start().put("minVertices", minVertices).put("maxVertices", maxVertices)
                    .put("minReach", minReach).put("jitter", JITTER).toMap();
        }

        @Override
        public List<Position> draw(double width, double height, Chance chance) {
            int vertices = minVertices + chance.index(maxVertices - minVertices + 1);
            List<Position> polygon = new ArrayList<>(vertices);
            for (int i = 0; i < vertices; i++) {
                double jitter = chance.uniform(-JITTER, JITTER);
                double reach = chance.uniform(minReach, 1.0);
                double angle = 2 * Math.PI * (i + jitter) / vertices;
                double toEdge = toEdge(width / 2, height / 2, angle);
                polygon.add(new Position(width / 2 + reach * toEdge * Math.cos(angle),
                        height / 2 + reach * toEdge * Math.sin(angle)));
            }
            return polygon;
        }

        /** How far from the middle of a box of half-sides {@code hx}, {@code hy} its edge is at {@code angle}. */
        private static double toEdge(double hx, double hy, double angle) {
            double cos = Math.abs(Math.cos(angle));
            double sin = Math.abs(Math.sin(angle));
            return Math.min(cos == 0.0 ? Double.POSITIVE_INFINITY : hx / cos,
                    sin == 0.0 ? Double.POSITIVE_INFINITY : hy / sin);
        }
    }

    /**
     * {@code outline} drawn already, as {@code polygon}, for what must know an area's shape before it is made; it says
     * in the log what the outline does.
     */
    record Drawn(Outline outline, List<Position> polygon) implements Outline {

        @Override
        public String type() {
            return outline.type();
        }

        @Override
        public Map<String, Object> params() {
            return outline.params();
        }

        @Override
        public List<Position> draw(double width, double height, Chance chance) {
            return polygon;
        }

        @Override
        public double leastShare() {
            return outline.leastShare();
        }
    }

    /** Whether {@code position} is inside {@code polygon} (even-odd rule; a simple polygon, either way round). */
    static boolean contains(List<Position> polygon, Position position) {
        boolean inside = false;
        for (int i = 0, j = polygon.size() - 1; i < polygon.size(); j = i++) {
            Position current = polygon.get(i);
            Position previous = polygon.get(j);
            if ((current.y() > position.y()) != (previous.y() > position.y())
                    && position.x() < (previous.x() - current.x()) * (position.y() - current.y())
                            / (previous.y() - current.y()) + current.x()) {
                inside = !inside;
            }
        }
        return inside;
    }
}
