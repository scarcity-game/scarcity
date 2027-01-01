package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Segment;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Predicate;

/**
 * A walled fortress of rooms on the rhombitrihexagonal tiling in a cave of another tiling (#1699): the {@code patch}
 * the tiling fills ({@link #tessellation}), its {@code hexes}, how they are {@code rooms}, and its {@code gates}. As
 * the {@link Site} of a {@link CaveGenerator} it is rock to the cave, which grows round a strip of cleared ground
 * along its wall and an open place before each gate: the rooms and the gates are opened after, so the ways of the cave
 * need none of it.
 *
 * <p>The outer wall is the cells of the patch near its edge, {@link #WALL} edges thick. Further in, a cell is floor
 * when every hexagon it belongs to is of one room ({@link Rooms}), so the walls between rooms are a square or a
 * triangle thick; floor that no way leads to is left rock.
 */
public record Fortress(Patch patch, Hexes hexes, Rooms rooms, List<Gate> gates) implements Site {

    /** How far from the patch's edge the middle of a floor cell is at least, in edges: the outer wall. */
    static final double WALL = 1.7;

    /** How far from a gate's line the middle of a cell of it is at most, in edges. */
    private static final double HALF_GATE = 1.5;
    /** How far from the patch the middle of a cell of the cleared ground round it is at most, in edges. */
    private static final double CLEARED = 2.5;
    /** The radius of the open ground before a gate: in edges, but no less than this many metres. */
    private static final double FORECOURT = 2.5;
    /** How far beyond a narrow passer's way a door's sides are at least, in metres. */
    private static final double DOOR_SPARE = 0.05;

    /**
     * A way through the outer wall in the middle of side {@code side} of the patch, from its {@code mouth} on the line
     * to {@code within}, among the first hexagons; {@code out} is the direction it faces.
     */
    public record Gate(int side, Position mouth, Position within, double out) {
    }

    public Fortress {
        gates = List.copyOf(gates);
    }

    /**
     * The least cell side of an area with a fortress: a door is one square wide, and the widest creature the area is
     * made for, of radius {@code passerRadius}, must pass it.
     */
    public static double leastSide(double passerRadius) {
        return Math.max(WorldGen.cellSize(passerRadius), roomSide(passerRadius));
    }

    /**
     * The cell side of the rooms' tiling: the least with such doors. Rooms of a big passer are of smaller cells than
     * the cave's, which must fit it in a single cell of any tiling.
     */
    static double roomSide(double passerRadius) {
        return Math.max(WorldGen.MIN_CELL,
                (2 * (passerRadius + WorldGen.MARGIN) + DOOR_SPARE) / Tessellation.Rhombitrihexagonal.EDGE);
    }

    /**
     * A fortress for an area of the {@code outline} (a simple polygon in area coordinates) with cells of mean area
     * {@code side²}, drawn from {@code chance}; empty when none of those drawn fits with cave round it.
     *
     * @throws IllegalArgumentException if the side is below {@link #leastSide}
     */
    public static Optional<Fortress> fit(List<Position> outline, double side, double passerRadius, Chance chance) {
        if (side < leastSide(passerRadius)) {
            throw new IllegalArgumentException("fortress: cell side " + side + " m is below " + leastSide(passerRadius)
                    + " m, the least with doors a passer of radius " + passerRadius + " m fits through");
        }
        return new FortressDraft(outline, side, roomSide(passerRadius)).draw(chance);
    }

    /** {@code outer} with this fortress' tiling, of its own cell side, in its patch. */
    public Tessellation tessellation(Tessellation outer) {
        return new Tessellation.Inlaid(outer,
                new Tessellation.Sized(new Tessellation.Rhombitrihexagonal(hexes.anchor()),
                        hexes.edge() / Tessellation.Rhombitrihexagonal.EDGE),
                patch);
    }

    /** Whether the cell of the patch with its middle at {@code position} is open floor. */
    public boolean floor(Position position) {
        return patch.distance(position) >= WALL * hexes.edge() && rooms.floor(hexes.of(position))
                || gates.stream().anyMatch(gate -> inGate(gate, position));
    }

    /** The room the floor at {@code position} is in, by its number; none in a wall, a doorway or a gate. */
    public OptionalInt roomAt(Position position) {
        if (!floor(position) || gates.stream().anyMatch(gate -> inGate(gate, position))) {
            return OptionalInt.empty();
        }
        List<Integer> own = hexes.of(position).stream().map(rooms.of()::get).distinct().toList();
        return own.size() == 1 ? OptionalInt.of(own.getFirst()) : OptionalInt.empty();
    }

    private boolean inGate(Gate gate, Position position) {
        Segment way = new Segment(gate.mouth().toward(gate.out(), hexes.edge()), gate.within());
        return way.distance(position) <= HALF_GATE * hexes.edge();
    }

    @Override
    public Parts parts(CellGraph graph) {
        BitSet rock = patch.cells(graph);
        BitSet floor = new BitSet(graph.size());
        rock.stream().filter(cell -> floor(graph.centroid(cell))).forEach(floor::set);
        floor = new OpenCells(graph, floor).biggestPart();
        BitSet cleared = outside(graph, rock, middle -> patch.distance(middle) <= CLEARED * hexes.edge());
        List<BitSet> forecourts = gates.stream().map(gate -> forecourt(gate, graph, rock)).toList();
        forecourts.forEach(cleared::or);
        return new Parts(cleared, forecourts, false, rock, floor);
    }

    /** The cave's cells before {@code gate}. */
    private BitSet forecourt(Gate gate, CellGraph graph, BitSet rock) {
        double radius = Math.max(FORECOURT, FORECOURT * hexes.edge());
        Position middle = gate.mouth().toward(gate.out(), radius / 2);
        return outside(graph, rock, centroid -> centroid.distanceTo(middle) <= radius);
    }

    /** The cave's cells whose middles are as {@code near} says, but those on the area's edge. */
    private static BitSet outside(CellGraph graph, BitSet rock, Predicate<Position> near) {
        BitSet cells = new BitSet(graph.size());
        for (int cell = 0; cell < graph.size(); cell++) {
            if (!rock.get(cell) && !graph.onBorder(cell) && near.test(graph.centroid(cell))) {
                cells.set(cell);
            }
        }
        return cells;
    }

    @Override
    public Map<String, Object> params() {
        return Map.of("fortress", Params.start().put("corners", patch.corners()).put("rooms", rooms.count())
                .put("gates", gates.stream().map(Gate::side).toList()).toMap());
    }
}
