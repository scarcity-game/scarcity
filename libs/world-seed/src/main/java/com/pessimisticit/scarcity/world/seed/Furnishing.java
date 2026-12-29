package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.gen.Layout;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.ConvexOutline;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.Segment;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;

/**
 * The scenery of a level as it is made (docs/areas.md, "Scenery"), put where nothing else is. Every draw is unlogged.
 *
 * @param spawnTable what it is drawn from
 * @param widest     the radius of the biggest creature the level was made for: a solid piece shuts no way to it
 */
record Furnishing(SpawnTable spawnTable, double widest) {

    /** The least distance between two pieces, and from one to a stairs or to what is there already, in metres. */
    static final double APART = 1.2;

    /** How far a piece on a wall is from its face, in metres: on the floor's side of it, so it is seen from there. */
    static final double OFF_WALL = 0.05;

    /** What is left free between a solid piece and a wall, or a mover that passes it, in metres. */
    private static final double SPARE = 0.05;

    /** How many spots are tried for a solid piece before it is left out. */
    private static final int ATTEMPTS = 30;

    /** A place for a piece: {@code clearance} metres from the nearest wall, on one that faces {@code direction}. */
    private record Spot(Position position, double clearance, double direction) {
    }

    /**
     * The scenery of the level laid out as {@code layout} in {@code box}, without ids: how many, as
     * {@link Population#count}, then for each which ({@link SpawnTable#scenery}), its spot, any of the free ones
     * alike, and its size and turn. One with no spot left is not made.
     *
     * @param there what stands or lies on the level already
     */
    List<Entity> furnish(LevelShape.Box box, Layout layout, List<Entity> there, RandomGenerator rng) {
        if (spawnTable.dungeonBranch().scenery().isEmpty()) {
            return List.of();
        }
        int count = Population.count(box, spawnTable.dungeonBranch().squareMetresPerScenery(), rng);
        List<Spot> onFloor = floor(layout);
        List<Spot> onWalls = faces(layout);
        List<Position> taken = new ArrayList<>(layout.stairs());
        there.forEach(entity -> taken.add(entity.position()));
        Ways ways = new Ways(layout, taken);
        List<Entity> made = new ArrayList<>();
        for (int each = 0; each < count; each++) {
            Scenery piece = spawnTable.scenery(rng);
            List<Spot> free = (piece.mounted() ? onWalls : onFloor).stream()
                    .filter(spot -> taken.stream().allMatch(other -> other.distanceTo(spot.position()) >= APART))
                    .toList();
            Optional<Spot> drawn = piece.overlap() ? any(free, rng) : ways.beside(piece, free, rng);
            drawn.ifPresent(spot -> {
                taken.add(spot.position());
                made.add(placed(piece, spot, rng));
            });
        }
        return made;
    }

    private static Optional<Spot> any(List<Spot> spots, RandomGenerator rng) {
        return spots.isEmpty() ? Optional.empty() : Optional.of(spots.get(new Chance(rng).index(spots.size())));
    }

    /**
     * The ways through a level, which solid pieces must leave open: planning keeps a mover out of every cell it can't
     * stand anywhere in for what is in it, so those a piece shuts must not part the rest.
     */
    private final class Ways {

        private final List<Cell> open;
        private final Reach reach;
        /** The cells things were put in the middle of already. */
        private final Set<String> used;
        /** For each radius a mover may have, the cells shut to it. */
        private final Map<Double, Set<String>> shut;

        Ways(Layout layout, List<Position> taken) {
            this.open = layout.cells().stream().filter(cell -> cell.kind().open()).toList();
            this.reach = new Reach(layout);
            this.used = taken.stream().map(at -> Reach.at(open, at).id()).collect(Collectors.toSet());
            this.shut = new HashMap<>();
            shut.put(Levels.PASSER_RADIUS, Set.of());
            shut.put(widest, Set.of());
        }

        /** One of {@code free} where the solid {@code piece} shuts no way, drawn; empty if none tried would do. */
        Optional<Spot> beside(Scenery piece, List<Spot> free, RandomGenerator rng) {
            List<Spot> left = new ArrayList<>(free);
            left.removeIf(spot -> spot.clearance() < piece.radius() + SPARE);
            for (int attempt = 0; attempt < ATTEMPTS && !left.isEmpty(); attempt++) {
                Spot spot = left.remove(new Chance(rng).index(left.size()));
                if (shutsNoWay(spot.position(), piece.radius())) {
                    shut.replaceAll((radius, _) -> shutBy(spot.position(), piece.radius(), radius));
                    return Optional.of(spot);
                }
            }
            return Optional.empty();
        }

        private boolean shutsNoWay(Position at, double pieceRadius) {
            return shut.keySet().stream().allMatch(radius -> {
                Set<String> now = shutBy(at, pieceRadius, radius);
                Set<String> wanted = reach.cells(radius, shut.get(radius));
                wanted.removeAll(now);
                return Collections.disjoint(now, used) && reach.cells(radius, now).containsAll(wanted);
            });
        }

        /** The cells shut to a mover of {@code radius} with a piece of {@code pieceRadius} there too. */
        private Set<String> shutBy(Position at, double pieceRadius, double radius) {
            Set<String> all = new HashSet<>(shut.get(radius));
            open.stream().filter(cell -> cell.distanceTo(at) <= pieceRadius + radius + SPARE)
                    .forEach(cell -> all.add(cell.id()));
            return all;
        }
    }

    /** {@code piece} at {@code position} in {@code layout}, or on the nearest wall's face if it belongs on one. */
    Entity at(Scenery piece, Layout layout, Position position, RandomGenerator rng) {
        Spot nearest = (piece.mounted() ? faces(layout) : floor(layout)).stream()
                .min(Comparator.<Spot>comparingDouble(spot -> spot.position().distanceTo(position))
                        .thenComparingDouble(Spot::direction)).orElseThrow();
        return placed(piece, nearest, rng);
    }

    /** {@code piece} on {@code spot}: a mark as big as fits there and turned any way, a solid one of its own mass. */
    private static Entity placed(Scenery piece, Spot spot, RandomGenerator rng) {
        Entity at = piece.withPosition(spot.position());
        Draws draws = new Draws(rng);
        if (piece.mounted()) {
            return ((Scenery) at).pointing(spot.direction());
        }
        if (!piece.overlap()) {
            return at.withMass(draws.vary(piece.mass(), Draws.VARIATION).value());
        }
        double radius = Math.min(draws.vary(piece.radius(), Draws.VARIATION).value(), spot.clearance());
        return ((Scenery) at.withRadius(radius)).pointing(draws.uniform(0.0, 2 * Math.PI).value());
    }

    /** The middles of the floor cells, in the layout's order. */
    private static List<Spot> floor(Layout layout) {
        return layout.cells().stream().filter(cell -> cell.kind().open())
                .map(cell -> new Spot(cell.position(), cell.clearance(), 0.0)).toList();
    }

    /** The middles of the walls' faces, each just off its wall and facing the floor before it. */
    private static List<Spot> faces(Layout layout) {
        Map<String, Cell> cells = new HashMap<>();
        layout.cells().forEach(cell -> cells.put(cell.id(), cell));
        List<Spot> faces = new ArrayList<>();
        for (Cell cell : layout.cells()) {
            ConvexOutline outline = new ConvexOutline(cell.polygon());
            for (int edge = 0; cell.kind().open() && edge < cell.neighbours().size(); edge++) {
                Cell across = cells.get(cell.neighbours().get(edge).cell());
                if (across != null && across.kind() == Cell.Kind.WALL) {
                    faces.add(face(outline.edge(edge)));
                }
            }
        }
        return faces;
    }

    /** On an edge of a floor cell, which lies to its left: cells go counter-clockwise. */
    private static Spot face(Segment edge) {
        Position from = edge.from();
        Position to = edge.to();
        double inward = Math.atan2(to.y() - from.y(), to.x() - from.x()) + Math.PI / 2;
        return new Spot(from.midpoint(to).toward(inward, OFF_WALL), 0.0, inward);
    }
}
