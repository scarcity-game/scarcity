package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.gen.Fortress;
import com.pessimisticit.scarcity.world.gen.Layout;
import com.pessimisticit.scarcity.world.gen.Rooms;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.ConvexOutline;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.Segment;
import com.pessimisticit.scarcity.world.model.rules.DungeonBranch;
import com.pessimisticit.scarcity.world.model.rules.Fitting;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The scenery of an area as it is made (docs/areas.md, "Scenery"), put where nothing else is. Every draw is unlogged.
 *
 * @param spawnTable what it is drawn from
 * @param widest     the radius of the biggest creature the area was made for: a solid piece shuts no way to it
 */
record Furnishing(SpawnTable spawnTable, double widest) {

    /** The least distance between two pieces, and from one to a stairs or to what is there already, in metres. */
    static final double APART = 1.2;

    /** How far a piece on a wall is from its face, in metres: on the floor's side of it, so it is seen from there. */
    static final double OFF_WALL = 0.05;

    /** What is left free between a solid piece and a wall, or a mover that passes it, in metres. */
    static final double SPARE = 0.05;

    /** How many spots are tried for a piece before it is left out. */
    private static final int ATTEMPTS = 30;

    /** The least distance between two marks of wear, and from one to what is there already, in metres. */
    private static final double MARKS_APART = 0.6;

    /** The least share of its size a mark has: it is made smaller to fit beside a wall. */
    private static final double SMALLEST = 0.5;

    /** A place for a piece: {@code clearance} metres from the nearest wall, on one that faces {@code direction}. */
    private record Spot(Position position, double clearance, double direction) {
    }

    /** A wall's face before a floor cell, which faces {@code direction}. */
    private record Face(Segment edge, double direction) {

        /** Just off the wall, {@code share} of the way along. */
        Spot at(double share) {
            Position from = edge.from();
            Position on = from.toward(from.angleTo(edge.to()), share * from.distanceTo(edge.to()));
            return new Spot(on.toward(direction, OFF_WALL), 0.0, direction);
        }

        /** Anywhere a piece of {@code radius} doesn't stick out past an end; on a short face, in its middle half. */
        Spot anywhere(double radius, RandomGenerator rng) {
            double end = Math.min(0.25, radius / edge.from().distanceTo(edge.to()));
            return at(new Draws(rng).uniform(end, 1.0 - end).value());
        }
    }

    /** How many solid fixtures an altar may have, twice this and up. */
    private static final int LEAST_PAIRS = 2;
    private static final int MOST_PAIRS = 4;

    /** How many turns of a ring of fixtures are tried, within the step between two of them, before one has fewer. */
    private static final int TURNS = 12;

    /** How far from the altar's side the middle of what lies at its foot is, beyond its radius, in metres. */
    private static final double FOOT_GAP = 0.1;

    /** What the rooms of a fortress may be. */
    private static final List<Fitting> ROOM_KINDS = List.of(Fitting.BARRACKS, Fitting.STORE, Fitting.MESS);
    /** A room has a piece to so many of its cells, and no more than so many. */
    private static final int CELLS_PER_FITTING = 12;
    private static final int MOST_FITTINGS = 4;
    /** The least distance between the pieces of a room, in metres. */
    private static final double FITTINGS_APART = 0.9;
    /** How far from the wall the side of a room's piece is at most, in metres. */
    private static final double BY_WALL = 0.5;

    /** Where a piece may be put. */
    private interface Allowed {
        boolean at(Position position);
    }

    /** An area being furnished: where there is room, and what is {@code taken}. */
    private final class Place {

        private final OpenFloor openFloor;
        private final List<Face> faces;
        private final List<Position> taken;
        private final Ways ways;
        private final RandomGenerator rng;
        Place(Layout layout, List<Entity> there, RandomGenerator rng) {
            this.openFloor = new OpenFloor(layout);
            this.faces = faces(layout);
            this.taken = new ArrayList<>(layout.stairs());
            there.forEach(entity -> taken.add(entity.position()));
            this.ways = new Ways(layout, taken);
            this.rng = rng;
        }

        /** {@code piece} put somewhere it {@code may} be, {@code apart} metres from all there is; empty if no room. */
        Optional<Entity> put(Scenery piece, double apart, Allowed may) {
            return put(openFloor.cells(), piece, apart, may);
        }

        /** The same, in one of {@code cells} if it stands on the floor. */
        private Optional<Entity> put(List<Cell> cells, Scenery piece, double apart, Allowed may) {
            Optional<Spot> drawn = piece.mounted() ? onWall(piece, apart, may)
                    : onFloor(cells, piece, new OpenFloor.Need(piece.overlap() ? SMALLEST * piece.radius()
                            : piece.radius() + SPARE, apart), may);
            return drawn.map(spot -> take(piece, spot));
        }

        /**
         * The altar in the middle of a fortress's hall, a few pieces by the walls of each room round it, as its drawn
         * kind has them, and on the walls inside as many hangings as there are rooms. Nothing solid stands where a
         * guard does inside a gate.
         */
        List<Entity> fortress(FortressSite site) {
            Fortress fortress = site.fortress();
            Chance chance = new Chance(rng);
            List<Entity> made = new ArrayList<>();
            made.add(take(Scenery.of(Scenery.ALTAR), new Spot(site.middle(), fortress.hexes().edge(), 0.0)));
            fortress.gates().forEach(gate -> taken.add(gate.within()));
            for (int room = Rooms.HALL + 1; room < fortress.rooms().count(); room++) {
                furnishRoom(fortress, room, ROOM_KINDS.get(chance.index(ROOM_KINDS.size())), made);
            }
            for (int each = 0; each < fortress.rooms().count(); each++) {
                put(spawnTable.fitting(rng, Fitting.HANGING), APART, site.patch()::covers).ifPresent(made::add);
            }
            return made;
        }

        private void furnishRoom(Fortress fortress, int room, Fitting kind, List<Entity> made) {
            List<Cell> cells = openFloor.cells().stream()
                    .filter(cell -> fortress.roomAt(cell.position()).equals(OptionalInt.of(room))).toList();
            int pieces = cells.isEmpty() ? 0 : Math.min(MOST_FITTINGS, 1 + cells.size() / CELLS_PER_FITTING);
            for (int each = 0; each < pieces; each++) {
                Scenery piece = spawnTable.fitting(rng, kind);
                put(cells, piece, FITTINGS_APART,
                        at -> openFloor.clearance(at) <= piece.radius() + BY_WALL).ifPresent(made::add);
            }
        }

        private Entity take(Scenery piece, Spot spot) {
            taken.add(spot.position());
            if (!piece.overlap()) {
                ways.shut(spot.position(), piece.radius());
            }
            return placed(piece, spot, rng);
        }

        /**
         * The altar in the middle of its patch, solid fixtures of two kinds by turns evenly round it, and two or four
         * of what lies at its foot, turned to it.
         */
        List<Entity> altar(AltarSite site) {
            Chance chance = new Chance(rng);
            List<Entity> made = new ArrayList<>();
            made.add(take(Scenery.of(Scenery.ALTAR), new Spot(site.middle(), site.inradius(), 0.0)));
            List<Scenery> kinds = List.of(spawnTable.altarFixture(rng, false), spawnTable.altarFixture(rng, false));
            int count = 2 * (LEAST_PAIRS + chance.index(MOST_PAIRS - LEAST_PAIRS + 1));
            made.addAll(ringed(site, kinds, count, chance.uniform(0.0, 2 * Math.PI)));
            made.addAll(atFoot(site, spawnTable.altarFixture(rng, true), 2 * (1 + chance.index(2)), chance));
            return made;
        }

        /**
         * {@code count} fixtures of {@code kinds} by turns, evenly round the altar and turned so that none shuts a way;
         * two fewer where no turn of so many does.
         */
        private List<Entity> ringed(AltarSite site, List<Scenery> kinds, int count, double angle) {
            for (int pieces = count; pieces > 0; pieces -= 2) {
                for (int turn = 0; turn < TURNS; turn++) {
                    List<Position> round = site.ring(pieces, site.fixtureRing(),
                            angle + turn * 2 * Math.PI / pieces / TURNS);
                    if (ways.leaveOpen(round, kinds)) {
                        return IntStream.range(0, round.size()).mapToObj(each -> take(kinds.get(each % kinds.size()),
                                new Spot(round.get(each), site.inradius() - site.fixtureRing(), 0.0))).toList();
                    }
                }
            }
            return List.of();
        }

        private List<Entity> atFoot(AltarSite site, Scenery piece, int count, Chance chance) {
            double out = InlaidSite.altarRadius() + piece.radius() + FOOT_GAP;
            List<Position> places = site.ring(count, out, chance.uniform(0.0, 2 * Math.PI));
            taken.addAll(places);
            return places.stream()
                    .<Entity>map(at -> ((Scenery) piece.withPosition(at)).pointing(at.angleTo(site.middle())))
                    .toList();
        }

        private Optional<Spot> onWall(Scenery piece, double apart, Allowed may) {
            for (int attempt = 0; attempt < ATTEMPTS && !faces.isEmpty(); attempt++) {
                Spot spot = faces.get(new Chance(rng).index(faces.size())).anywhere(piece.radius(), rng);
                if (may.at(spot.position())
                        && taken.stream().allMatch(other -> other.distanceTo(spot.position()) >= apart)) {
                    return Optional.of(spot);
                }
            }
            return Optional.empty();
        }

        private Optional<Spot> onFloor(List<Cell> cells, Scenery piece, OpenFloor.Need need, Allowed may) {
            for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
                Optional<Position> at = openFloor.in(cells.get(new Chance(rng).index(cells.size())), need, taken, rng);
                if (at.filter(may::at).isPresent() && (piece.overlap() || ways.shutsNoWay(at.get(), piece.radius()))) {
                    return Optional.of(new Spot(at.get(), openFloor.clearance(at.get()), 0.0));
                }
            }
            return Optional.empty();
        }
    }

    /**
     * The scenery of the area laid out as {@code layout} in {@code box}, without ids: first the pieces
     * ({@link SpawnTable#scenery}), then the marks of wear ({@link SpawnTable#mark}). How many of each, as
     * {@link Population#count}, then for each which, its spot, anywhere there is room, and its size and turn. One
     * there is no room for is not made.
     *
     * @param there what stands or lies in the area already, but the guards of what is inlaid, who may move from where
     *              they are
     * @param site  what is inlaid in it, furnished first; null with nothing
     */
    List<Entity> furnish(AreaShape.Box box, Layout layout, List<Entity> there, InlaidSite site,
            RandomGenerator rng) {
        DungeonBranch branch = spawnTable.dungeonBranch();
        Place place = new Place(layout, there, rng);
        // Furnishing keeps out of what is inlaid; a mark, only from under its altar.
        Allowed offPatch = at -> site == null || !site.patch().covers(at);
        List<Entity> made = new ArrayList<>(switch (site) {
            case null -> List.<Entity>of();
            case AltarSite altarSite -> place.altar(altarSite);
            case FortressSite fortressSite -> place.fortress(fortressSite);
        });
        int pieces = branch.scenery().isEmpty() ? 0 : Population.count(box, branch.squareMetresPerScenery(), rng);
        for (int each = 0; each < pieces; each++) {
            place.put(spawnTable.scenery(rng), APART, offPatch).ifPresent(made::add);
        }
        int marks = branch.marks().isEmpty() ? 0 : Population.count(box, branch.squareMetresPerMark(), rng);
        for (int each = 0; each < marks; each++) {
            Scenery mark = spawnTable.mark(rng);
            place.put(mark, MARKS_APART, at -> site == null || !site.covered(at, mark.radius()))
                    .ifPresent(made::add);
        }
        return made;
    }

    /**
     * The ways through an area, which solid pieces must leave open: planning keeps a mover out of every cell it can't
     * stand anywhere in for what is in it, so those a piece shuts must not part the rest.
     */
    private final class Ways {

        private final List<Cell> open;
        private final Reach reach;
        /** The cells things were put in the middle of already. */
        private final Set<String> used;
        /** For each radius a mover may have, the cells shut to it. */
        private final Map<Double, Set<String>> shut;
        /** For each radius, the cells in reach with those shut; found when first asked for. */
        private final Map<Double, Set<String>> reached;

        Ways(Layout layout, List<Position> taken) {
            this.open = layout.cells().stream().filter(cell -> cell.kind().open()).toList();
            this.reach = new Reach(layout);
            this.used = taken.stream().map(at -> OpenFloor.at(open, at).id()).collect(Collectors.toSet());
            this.shut = new HashMap<>();
            this.reached = new HashMap<>();
            shut.put(GeneratedAreas.PASSER_RADIUS, Set.of());
            shut.put(widest, Set.of());
        }

        /** Notes that a solid piece of {@code pieceRadius} stands {@code at} there. */
        void shut(Position at, double pieceRadius) {
            shut.replaceAll((radius, _) -> shutBy(at, pieceRadius, radius));
            reached.clear();
        }

        /** Whether pieces of {@code kinds} by turns may stand at all of {@code places}. */
        boolean leaveOpen(List<Position> places, List<Scenery> kinds) {
            Map<Double, Set<String>> before = new HashMap<>(shut);
            boolean open = true;
            for (int each = 0; open && each < places.size(); each++) {
                double pieceRadius = kinds.get(each % kinds.size()).radius();
                open = shutsNoWay(places.get(each), pieceRadius);
                shut(places.get(each), pieceRadius);
            }
            shut.putAll(before);
            reached.clear();
            return open;
        }

        /** Whether a solid piece of {@code pieceRadius} may stand {@code at} there. */
        boolean shutsNoWay(Position at, double pieceRadius) {
            return shut.keySet().stream().allMatch(radius -> {
                Set<String> now = shutBy(at, pieceRadius, radius);
                if (!Collections.disjoint(now, used)) {
                    return false;
                }
                // Nothing more shut leaves all in reach that was.
                if (now.size() == shut.get(radius).size()) {
                    return true;
                }
                Set<String> wanted = new HashSet<>(reached.computeIfAbsent(radius,
                        _ -> reach.cells(radius, shut.get(radius))));
                wanted.removeAll(now);
                return reach.cells(radius, now).containsAll(wanted);
            });
        }

        /** The cells shut to a mover of {@code radius} with a piece of {@code pieceRadius} there too. */
        private Set<String> shutBy(Position at, double pieceRadius, double radius) {
            Set<String> all = new HashSet<>(shut.get(radius));
            all.addAll(reach.shutBy(at, pieceRadius, radius));
            return all;
        }
    }

    /** {@code piece} at {@code position} in {@code layout}, or on the nearest wall's face if it belongs on one. */
    Entity at(Scenery piece, Layout layout, Position position, RandomGenerator rng) {
        Spot nearest = (piece.mounted() ? faces(layout).stream().map(face -> face.at(0.5)) : middles(layout))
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

    /** The middles of the floor cells: what is drawn by hand stands on them. */
    private static Stream<Spot> middles(Layout layout) {
        return layout.cells().stream().filter(cell -> cell.kind().open())
                .map(cell -> new Spot(cell.position(), cell.clearance(), 0.0));
    }

    /** The walls' faces: edges of the floor cells before them, to whose left the floor lies. */
    private static List<Face> faces(Layout layout) {
        Map<String, Cell> cells = new HashMap<>();
        layout.cells().forEach(cell -> cells.put(cell.id(), cell));
        List<Face> faces = new ArrayList<>();
        for (Cell cell : layout.cells()) {
            ConvexOutline outline = new ConvexOutline(cell.polygon());
            for (int each = 0; cell.kind().open() && each < cell.neighbours().size(); each++) {
                Cell across = cells.get(cell.neighbours().get(each).cell());
                if (across != null && across.kind() == Cell.Kind.WALL) {
                    Segment edge = outline.edge(each);
                    faces.add(new Face(edge, edge.from().angleTo(edge.to()) + Math.PI / 2));
                }
            }
        }
        return faces;
    }
}
