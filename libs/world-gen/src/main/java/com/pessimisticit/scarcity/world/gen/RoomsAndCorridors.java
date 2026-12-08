package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Map;

/**
 * Rooms joined by corridors, on any {@link CellGraph} (#234): a drawn number of rooms, each a
 * drawn box in metres whose cells (those with their centroid inside it, never a border cell) are
 * opened; a room that would touch an earlier one is drawn again, up to {@code attempts} times.
 * Each room is joined to the one before by an L of cells one cell wide, the side of its bend
 * drawn. Then {@link Connectivity} makes sure every open cell is reachable from the first room.
 *
 * <p>As a {@link Generator} (#386): a one-cell corridor fits a disc of radius {@code need} when
 * every cell is at least {@code 2 need} wide (squares of {@link WorldGen#cellSize}), and then the
 * plan is as drawn. On narrower cells (Voronoi, Penrose) the corridors are widened where the disc
 * can't pass ({@link Passages}, as for caves). The stairs up are at
 * the first room's centre, the stairs down at the centre of the room farthest from it through open
 * cells, and there is a spawn at every other room cell; rooms the widening cut off are left out.
 */
public final class RoomsAndCorridors implements Generator {

    /**
     * How many rooms ({@code [minRooms, maxRooms]}), how big their sides are
     * ({@code [minSide, maxSide)} metres) and how often a room that touches another is drawn again.
     */
    public record Settings(int minRooms, int maxRooms, double minSide, double maxSide, int attempts) {
        public static final Settings DEFAULT = new Settings(4, 8, 2.4, 5.6, 20);

        public Settings {
            if (minRooms < 2 || maxRooms < minRooms) {
                throw new IllegalArgumentException("rooms: need 2 <= minRooms <= maxRooms, got " + minRooms + ", " + maxRooms);
            }
            if (!(minSide > 0.0) || !(maxSide > minSide) || attempts < 1) {
                throw new IllegalArgumentException("sides: need 0 < minSide < maxSide and attempts >= 1");
            }
        }

        /** The settings, as the log has them. */
        Params logged() {
            return Params.start()
                    .put("minRooms", minRooms)
                    .put("maxRooms", maxRooms)
                    .put("minSide", minSide)
                    .put("maxSide", maxSide)
                    .put("attempts", attempts);
        }
    }

    /** A room: its cells, and its centre, the cell nearest its box's middle, all of whose neighbours are in it. */
    public record Room(List<Integer> cells, int centre) {
        public Room {
            cells = List.copyOf(cells);
        }
    }

    /** The open cells, and the rooms among them in the order they were drawn. */
    public record Rooms(BitSet open, List<Room> rooms) {
        public Rooms {
            open = (BitSet) open.clone();
            rooms = List.copyOf(rooms);
        }

        @Override
        public BitSet open() {
            return (BitSet) open.clone();
        }
    }

    /** How far under {@code 2 need} a cell may be and still count as wide enough, in metres: rounding. */
    private static final double TOLERANCE = 1e-9;

    private final Settings settings;

    public RoomsAndCorridors(Settings settings) {
        this.settings = settings;
    }

    @Override
    public String type() {
        return "rooms-and-corridors";
    }

    @Override
    public Map<String, Object> params(double need) {
        return settings.logged().toMap();
    }

    @Override
    public Plan generate(CellGraph graph, Chance chance, double need) {
        Rooms drawn = rooms(graph, chance);
        BitSet open = drawn.open();
        BitSet region = wideEnough(graph, need) ? open : Passages.widen(graph, open, need);
        List<Room> rooms = drawn.rooms().stream().filter(room -> region.get(room.centre())).toList();
        if (rooms.size() < 2) {
            throw new IllegalStateException("rooms: " + rooms.size() + " room(s) a disc of " + need
                    + " m can reach; the cells are too small for " + settings);
        }
        int up = rooms.getFirst().centre();
        int[] steps = WorldGen.steps(graph, open, up);
        int down = rooms.get(1).centre();
        for (Room room : rooms) {
            if (steps[room.centre()] > steps[down]) {
                down = room.centre();
            }
        }
        List<Integer> spawns = new ArrayList<>();
        for (Room room : rooms) {
            for (int c : room.cells()) {
                if (c != up && c != down && open.get(c)) {
                    spawns.add(c);
                }
            }
        }
        return new Plan(open, up, down, spawns);
    }

    /** Whether every cell is at least {@code 2 need} wide, so a one-cell corridor fits the disc (to rounding). */
    static boolean wideEnough(CellGraph graph, double need) {
        for (int c = 0; c < graph.size(); c++) {
            if (width(graph.polygon(c)) < 2 * need - TOLERANCE) {
                return false;
            }
        }
        return true;
    }

    /** A convex polygon's width: the least distance between two parallel lines either side of it. */
    static double width(List<Position> polygon) {
        double width = Double.POSITIVE_INFINITY;
        for (int i = 0; i < polygon.size(); i++) {
            Position vertexA = polygon.get(i);
            Position vertexB = polygon.get((i + 1) % polygon.size());
            double length = vertexA.distanceTo(vertexB);
            double far = 0.0;
            for (Position p : polygon) {
                far = Math.max(far, Math.abs((vertexB.x() - vertexA.x()) * (p.y() - vertexA.y()) - (vertexB.y() - vertexA.y()) * (p.x() - vertexA.x())) / length);
            }
            width = Math.min(width, far);
        }
        return width;
    }

    /** The rooms and their corridors, before any widening. */
    public Rooms rooms(CellGraph graph, Chance chance) {
        BitSet open = new BitSet(graph.size());
        List<Room> rooms = new ArrayList<>();
        int count = settings.minRooms() + chance.index(settings.maxRooms() - settings.minRooms() + 1);
        for (int i = 0; i < count; i++) {
            Room room = place(graph, chance, open);
            if (room != null) {
                room.cells().forEach(open::set);
                rooms.add(room);
            }
        }
        if (rooms.size() < 2) {
            throw new IllegalStateException("only " + rooms.size() + " room(s) fit; the area is too small for "
                    + settings);
        }
        for (int i = 1; i < rooms.size(); i++) {
            corridor(graph, open, rooms.get(i - 1).centre(), rooms.get(i).centre(),
                    chance.bernoulli(0.5));
        }
        Connectivity.connect(graph, open, rooms.getFirst().centre());
        return new Rooms(open, rooms.stream().filter(room -> open.get(room.centre())).toList());
    }

    /** A room: drawn until it touches no open cell, or null after {@code attempts}. */
    private Room place(CellGraph graph, Chance chance, BitSet open) {
        List<Position> bounds = graph.bounds();
        double margin = graph.minEdge();
        for (int t = 0; t < settings.attempts(); t++) {
            double width = chance.uniform(settings.minSide(), settings.maxSide());
            double height = chance.uniform(settings.minSide(), settings.maxSide());
            double xMax = bounds.get(1).x() - margin - width;
            double yMax = bounds.get(1).y() - margin - height;
            double x0 = bounds.get(0).x() + margin;
            double y0 = bounds.get(0).y() + margin;
            if (xMax <= x0 || yMax <= y0) {
                continue;
            }
            double x = chance.uniform(x0, xMax);
            double y = chance.uniform(y0, yMax);
            Room room = room(graph, x, y, x + width, y + height);
            if (room != null && !touches(graph, room, open)) {
                return room;
            }
        }
        return null;
    }

    /** The cells of the box [x0, x1] x [y0, y1], or null when it has no cell all of whose neighbours are in it. */
    static Room room(CellGraph graph, double x0, double y0, double x1, double y1) {
        BitSet in = new BitSet(graph.size());
        for (int c = 0; c < graph.size(); c++) {
            if (!graph.onBorder(c) && within(graph.centroid(c), x0, y0, x1, y1)) {
                in.set(c);
            }
        }
        int centre = centre(graph, in, new Position((x0 + x1) / 2, (y0 + y1) / 2));
        return centre < 0 ? null : new Room(in.stream().boxed().toList(), centre);
    }

    private static boolean within(Position position, double x0, double y0, double x1, double y1) {
        return position.x() >= x0 && position.x() <= x1 && position.y() >= y0 && position.y() <= y1;
    }

    /** The cell of {@code in} nearest {@code middle} all of whose neighbours are in it; -1 if none is. */
    private static int centre(CellGraph graph, BitSet in, Position middle) {
        int centre = -1;
        double best = Double.POSITIVE_INFINITY;
        for (int c = in.nextSetBit(0); c >= 0; c = in.nextSetBit(c + 1)) {
            double distance = graph.centroid(c).distanceTo(middle);
            if (distance < best && graph.neighbours(c).stream().allMatch(in::get)) {
                best = distance;
                centre = c;
            }
        }
        return centre;
    }

    /** Whether the room's cells are open already or next to an open cell. */
    private static boolean touches(CellGraph graph, Room room, BitSet open) {
        for (int c : room.cells()) {
            if (open.get(c) || graph.neighbours(c).stream().anyMatch(open::get)) {
                return true;
            }
        }
        return false;
    }

    /** Opens the cells within half a cell of the L from cell {@code from} to cell {@code to}. */
    private static void corridor(CellGraph graph, BitSet open, int from, int to, boolean alongXFirst) {
        Position start = graph.centroid(from);
        Position end = graph.centroid(to);
        Position bend = alongXFirst ? new Position(end.x(), start.y()) : new Position(start.x(), end.y());
        double half = graph.minEdge() / 2;
        for (int c = 0; c < graph.size(); c++) {
            Position cellCentroid = graph.centroid(c);
            if (!graph.onBorder(c) && (near(cellCentroid, start, bend, half) || near(cellCentroid, bend, end, half))) {
                open.set(c);
            }
        }
    }

    /** Whether {@code position} is less than {@code half} from the segment from {@code start} to {@code end}. */
    private static boolean near(Position position, Position start, Position end, double half) {
        double ex = end.x() - start.x();
        double ey = end.y() - start.y();
        double len2 = ex * ex + ey * ey;
        double fraction = len2 == 0.0 ? 0.0 : Math.clamp(((position.x() - start.x()) * ex + (position.y() - start.y()) * ey) / len2, 0.0, 1.0);
        return Math.hypot(position.x() - (start.x() + fraction * ex), position.y() - (start.y() + fraction * ey)) < half;
    }
}
