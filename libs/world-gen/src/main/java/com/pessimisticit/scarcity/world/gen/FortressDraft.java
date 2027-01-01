package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.ConvexOutline;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Segment;
import com.pessimisticit.scarcity.world.model.Shape;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Draws a {@link Fortress} in an area's outline: 6 or 8 sides, its middle near the outline's, as many rings of hexagons
 * as leave cave round it and keep it at most half the area, its {@link Rooms} and its gates.
 */
record FortressDraft(List<Position> outline, double side, double roomSide) {

    private static final int LEAST_RINGS = 3;
    private static final int MOST_RINGS = 8;
    /** From the outermost whole ring's centres to the patch's side beyond them, in edges: the wall and half a room. */
    private static final double REACH = 2.8;
    /** How far a ring of hexagons reaches beyond the one inside it towards a side, in edges. */
    private static final double RING = (Math.sqrt(3) + 1) * Math.sqrt(3) / 2;
    /** The patch's share of the area in the outline: at least, and at most. */
    private static final double LEAST_SHARE = 0.2;
    private static final double MOST_SHARE = 0.48;
    /** How many cells of cave are left between the patch's corners and the outline, at least, in cell sides. */
    private static final double BAND = 2.5;
    /** The same in metres, at least: narrow cells pinch a strip of few small ones shut. */
    private static final double LEAST_BAND = 4.5;
    /** How far the middle may be from the outline's along each axis, in metres. */
    private static final double OFF_MIDDLE = 3.0;
    private static final int ATTEMPTS = 8;

    /**
     * Empty when none drawn fits. Either count of sides is tried, the drawn one first, each about middles drawn near
     * the outline's and at last the outline's own.
     */
    Optional<Fortress> draw(Chance chance) {
        int drawn = chance.bernoulli(0.5) ? 8 : 6;
        Shape.BoundingBox box = Shape.BoundingBox.around(outline);
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            double off = attempt < ATTEMPTS - 1 ? OFF_MIDDLE : 0.0;
            Position middle = new Position((box.minX() + box.maxX()) / 2 + off * chance.uniform(-1.0, 1.0),
                    (box.minY() + box.maxY()) / 2 + off * chance.uniform(-1.0, 1.0));
            for (int sides : List.of(drawn, 14 - drawn)) {
                int rings = rings(sides, middle);
                if (rings >= LEAST_RINGS) {
                    return Optional.of(build(sides, middle, rings, chance));
                }
            }
        }
        return Optional.empty();
    }

    private Fortress build(int sides, Position middle, int rings, Chance chance) {
        double edge = Tessellation.Rhombitrihexagonal.EDGE * roomSide;
        Patch patch = patch(sides, middle, rings);
        Hexes hexes = new Hexes(middle, edge);
        Rooms rooms = new RoomDraft(hexes, patch, rings).draw(chance);
        return new Fortress(patch, hexes, rooms, gates(patch, middle, edge, chance));
    }

    /** The most rings whose patch fits about {@code middle}; 0 when none does. */
    private int rings(int sides, Position middle) {
        double whole = new ConvexOutline(outline).area();
        for (int rings = MOST_RINGS; rings >= LEAST_RINGS; rings--) {
            Patch patch = patch(sides, middle, rings);
            double area = new ConvexOutline(patch.corners()).area();
            if (area <= MOST_SHARE * whole && inside(patch, middle, Math.max(BAND * side, LEAST_BAND))) {
                return area >= LEAST_SHARE * whole ? rings : 0;
            }
        }
        return 0;
    }

    /** Sides facing up and down: a hexagon's corners are on the lattice's rows, an octagon's sides level. */
    private Patch patch(int sides, Position middle, int rings) {
        double inradius = (RING * rings + REACH) * Tessellation.Rhombitrihexagonal.EDGE * roomSide;
        return Patch.regular(middle, inradius / Math.cos(Math.PI / sides), sides, sides == 6 ? 0.0 : Math.PI / 8);
    }

    /**
     * Whether the patch about {@code middle} is inside the outline, {@code band} metres from it all round: its
     * corners from the outline's edges, and the outline's corners from the patch.
     */
    private boolean inside(Patch patch, Position middle, double band) {
        if (!Outline.contains(outline, middle)
                || outline.stream().anyMatch(corner -> patch.covers(corner) || patch.distance(corner) < band)) {
            return false;
        }
        for (int corner = 0; corner < outline.size(); corner++) {
            Segment edge = new Segment(outline.get(corner), outline.get((corner + 1) % outline.size()));
            if (patch.corners().stream()
                    .anyMatch(of -> !Outline.contains(outline, of) || edge.distance(of) < band)) {
                return false;
            }
        }
        return true;
    }

    /** 2 or 3 gates, no two on neighbouring sides: any such choice of sides alike. */
    private static List<Fortress.Gate> gates(Patch patch, Position middle, double edge, Chance chance) {
        int sides = patch.corners().size();
        int count = 2 + chance.index(2);
        List<Integer> choices = IntStream.range(0, 1 << sides)
                .filter(set -> Integer.bitCount(set) == count && (set & (set << 1 | set >> sides - 1)) == 0)
                .boxed().toList();
        int chosen = choices.get(chance.index(choices.size()));
        List<Fortress.Gate> gates = new ArrayList<>(count);
        for (int each = 0; each < sides; each++) {
            if ((chosen >> each & 1) == 1) {
                Position mouth = patch.edge(each).along(0.5);
                double out = middle.angleTo(mouth);
                gates.add(new Fortress.Gate(each, mouth, mouth.toward(out + Math.PI, REACH * edge), out));
            }
        }
        return gates;
    }
}
