package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.gen.Outline;
import com.pessimisticit.scarcity.world.gen.Patch;
import com.pessimisticit.scarcity.world.gen.WorldGen;
import com.pessimisticit.scarcity.world.model.ConvexOutline;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Segment;
import com.pessimisticit.scarcity.world.model.mob.Variant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * Where an area's altar is (docs/areas.md, "Altars"): the open {@code patch} of worked floor round it, a regular
 * polygon about {@code middle} whose sides are {@code inradius} from it. From the altar outwards there stand the
 * guards, then the fixtures. The cave is kept open in the {@code clearing}, the patch and a margin of the cave's own
 * floor round it: a fixture near a wall would shut the ways that meet the patch.
 */
record AltarSite(Patch patch, Patch clearing, Position middle, double inradius) implements InlaidSite {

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
     * A patch drawn for {@code need} in {@code frame}, whose outline is drawn already ({@link Outline.Drawn}): its
     * sides, the radius of its circle, its turn and its middle, near the box's; empty if none of those drawn fits.
     */
    static Optional<AltarSite> draw(WorldGen.Frame frame, Need need, Chance chance) {
        List<Position> outline = frame.outline().draw(frame.width(), frame.height(), chance);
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
        return fixtureRing() - FIXTURE_RADIUS - InlaidSite.altarRadius() >= 2 * need.passer()
                && 2 * guardRing() * Math.sin(Math.PI / need.guards()) >= 2 * need.passer();
    }

    /** How far from the middle the guards stand: halfway from the altar to the fixtures. */
    double guardRing() {
        return (InlaidSite.altarRadius() + fixtureRing() - FIXTURE_RADIUS) / 2;
    }

    /** How far from the middle the solid fixtures stand. */
    double fixtureRing() {
        return inradius - FIXTURE_IN;
    }

    @Override
    public boolean apart(List<Position> arrivals, double clear) {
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

    /** Finds don't lie in the patch. */
    @Override
    public boolean findsKeptOut(Position position) {
        return patch.covers(position);
    }

    /** The guards stand evenly round the altar, turned by a drawn angle. */
    @Override
    public List<Inhabitant> post(Population population, RandomGenerator rng) {
        List<Variant> guards = population.guards();
        List<Position> places = ring(guards.size(), guardRing(), new Chance(rng).uniform(0.0, 2 * Math.PI));
        List<Inhabitant> posted = new ArrayList<>(guards.size());
        for (int each = 0; each < guards.size(); each++) {
            posted.add(population.at(guards.get(each), places.get(each), rng));
        }
        return posted;
    }
}
