package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.CaveGenerator;
import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.gen.Generator;
import com.pessimisticit.scarcity.world.gen.Layout;
import com.pessimisticit.scarcity.world.gen.Outline;
import com.pessimisticit.scarcity.world.gen.Patch;
import com.pessimisticit.scarcity.world.gen.Tessellation;
import com.pessimisticit.scarcity.world.gen.WorldGen;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.ConvexOutline;
import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.Segment;
import com.pessimisticit.scarcity.world.model.mob.Variant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * Where an area's altar is (docs/areas.md, "Altars"): the open {@code patch} of worked floor round it, a regular
 * polygon about {@code middle} whose sides are {@code inradius} from it. From the altar outwards there stand the
 * guards, then the fixtures. The cave is kept open in the {@code clearing}, the patch and a margin of the cave's own
 * floor round it: a fixture near a wall would shut the ways that meet the patch.
 */
record AltarSite(Patch patch, Patch clearing, Position middle, double inradius) {

    /** What the patch's cells are floored with: the area's own floor is none of it. */
    static final Floor FLOOR = Floor.FLAGSTONE;

    /** How far the clearing's circle is beyond the patch's, in metres. */
    private static final double MARGIN = 2.0;

    /** How far in from a patch's sides the middle of a solid fixture is, in metres: a way passes behind it. */
    private static final double FIXTURE_IN = 0.95;

    /** The radius of the widest solid fixture, in metres. */
    private static final double FIXTURE_RADIUS = 0.4;

    private static final int LEAST_SIDES = 6;
    private static final int MOST_SIDES = 12;

    /** The radius of the patch's circle, in metres: a truncated gaussian. */
    private static final double RADIUS_MEAN = 4.0;
    private static final double RADIUS_SD = 0.6;
    private static final double LEAST_RADIUS = 3.0;
    private static final double MOST_RADIUS = 5.5;

    /** How far the patch's middle may be from the box's along each axis, in metres. */
    private static final double OFF_MIDDLE = 4.0;

    /** How many patches are drawn for a ground before it is given up. */
    private static final int ATTEMPTS = 8;

    /** How many stand round an altar: 3 to 5, any alike. */
    static final int LEAST_GUARDS = 3;
    static final int GUARD_COUNTS = 3;

    /** A patch takes at most this share of the area in its outline: the cave is the rest. */
    private static final double MOST_SHARE = 0.25;

    /** How many cells of rock and floor are left between the patch and the outline, in cell sides. */
    private static final double SPARE_CELLS = 2.0;

    /**
     * What a patch must fit.
     *
     * @param passer the radius of the widest creature the area is made for
     * @param guards how many stand round the altar
     */
    record Need(double passer, int guards) {
    }

    /**
     * What an area is laid out with: its {@code frame}, {@code tessellation} and {@code generator}, and where its altar
     * is, null without one.
     */
    record Laying(WorldGen.Frame frame, Tessellation tessellation, Generator generator, AltarSite altarSite) {

        /**
         * These caves of {@code settings} with an open patch of hexagons for an altar: the outline is drawn now, then
         * the patch in it ({@link AltarSite#draw}). Empty if none fits.
         */
        Optional<Laying> withAltar(CaveGenerator.Settings settings, Need need, Chance chance) {
            WorldGen.Frame drawn = new WorldGen.Frame(frame.width(), frame.height(), frame.side(), new Drawn(
                    frame.outline(), frame.outline().draw(frame.width(), frame.height(), chance)));
            return draw(drawn, need, chance).map(site -> new Laying(drawn,
                    new Tessellation.Inlaid(tessellation, new Tessellation.Hexagons(), site.patch()),
                    new CaveGenerator(settings, site.clearing()), site));
        }
    }

    /**
     * A patch drawn for {@code need} in {@code frame}, whose outline is drawn already ({@link Drawn}): its sides, the
     * radius of its circle, its turn and its middle, near the box's; empty if none of those drawn fits.
     */
    private static Optional<AltarSite> draw(WorldGen.Frame frame, Need need, Chance chance) {
        List<Position> outline = polygon(frame, chance);
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            int sides = LEAST_SIDES + chance.index(MOST_SIDES - LEAST_SIDES + 1);
            double radius = chance.truncatedGaussian(RADIUS_MEAN, RADIUS_SD, LEAST_RADIUS, MOST_RADIUS);
            double angle = chance.uniform(0.0, 2 * Math.PI);
            Position middle = new Position(frame.width() / 2 + chance.uniform(-OFF_MIDDLE, OFF_MIDDLE),
                    frame.height() / 2 + chance.uniform(-OFF_MIDDLE, OFF_MIDDLE));
            AltarSite site = new AltarSite(Patch.regular(middle, radius, sides, angle),
                    Patch.regular(middle, radius + MARGIN, sides, angle), middle, radius * Math.cos(Math.PI / sides));
            if (site.roomy(need) && inside(outline, middle, radius + MARGIN + SPARE_CELLS * frame.side())
                    && Math.PI * radius * radius <= MOST_SHARE * new ConvexOutline(outline).area()) {
                return Optional.of(site);
            }
        }
        return Optional.empty();
    }

    /** The outline of {@code frame}, drawn from {@code chance}: the box's corners when it is the whole box. */
    private static List<Position> polygon(WorldGen.Frame frame, Chance chance) {
        List<Position> drawn = frame.outline().draw(frame.width(), frame.height(), chance);
        return drawn != null ? drawn : List.of(new Position(0.0, 0.0), new Position(frame.width(), 0.0),
                new Position(frame.width(), frame.height()), new Position(0.0, frame.height()));
    }

    /** Whether the circle of {@code radius} about {@code middle} is inside {@code polygon}. */
    private static boolean inside(List<Position> polygon, Position middle, double radius) {
        boolean clear = Outline.contains(polygon, middle);
        for (int corner = 0; clear && corner < polygon.size(); corner++) {
            Segment side = new Segment(polygon.get(corner), polygon.get((corner + 1) % polygon.size()));
            clear = side.distance(middle) >= radius;
        }
        return clear;
    }

    /**
     * Whether the widest creature has a way round the altar inside the fixtures, and the guards stand clear of each
     * other.
     */
    private boolean roomy(Need need) {
        return fixtureRing() - FIXTURE_RADIUS - altarRadius() >= 2 * need.passer()
                && 2 * guardRing() * Math.sin(Math.PI / need.guards()) >= 2 * need.passer();
    }

    static double altarRadius() {
        return Scenery.of(Scenery.ALTAR).radius();
    }

    /** Whether a mark of {@code radius} at {@code position} would lie partly under the altar. */
    boolean covered(Position position, double radius) {
        return position.distanceTo(middle) < altarRadius() + radius;
    }

    /** How far from the middle the guards stand: halfway from the altar to the fixtures. */
    double guardRing() {
        return (altarRadius() + fixtureRing() - FIXTURE_RADIUS) / 2;
    }

    /** How far from the middle the solid fixtures stand. */
    double fixtureRing() {
        return inradius - FIXTURE_IN;
    }

    /** Whether every one of {@code arrivals} is at least {@code clear} metres from where the guards stand. */
    boolean apart(List<Position> arrivals, double clear) {
        return arrivals.stream().allMatch(arrival -> arrival.distanceTo(middle) >= guardRing() + clear);
    }

    /** {@code count} places evenly round the altar, {@code out} from the middle, the first at {@code angle}. */
    List<Position> ring(int count, double out, double angle) {
        List<Position> places = new ArrayList<>(count);
        for (int each = 0; each < count; each++) {
            places.add(middle.toward(angle + 2 * Math.PI * each / count, out));
        }
        return places;
    }

    /** The guards, made and put evenly round the altar, turned by a drawn angle. */
    List<Inhabitant> post(Population population, RandomGenerator rng) {
        List<Variant> guards = population.guards();
        List<Position> places = ring(guards.size(), guardRing(), new Chance(rng).uniform(0.0, 2 * Math.PI));
        List<Inhabitant> posted = new ArrayList<>(guards.size());
        for (int each = 0; each < guards.size(); each++) {
            posted.add(population.at(guards.get(each), places.get(each), rng));
        }
        return posted;
    }

    /** {@code layout} with the floor cells in the patch floored with {@link #FLOOR}. */
    Layout paved(Layout layout) {
        List<Cell> cells = layout.cells().stream()
                .map(cell -> cell.kind().open() && patch.covers(cell.position()) ? cell.withFloor(FLOOR) : cell)
                .toList();
        return new Layout(layout.walls(), cells, layout.outer(), layout.openCells(), layout.ups(), layout.downs(),
                layout.spawns());
    }

    /** An outline drawn already, kept as its own kind says it in the log. */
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
}
