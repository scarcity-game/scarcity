package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * Tunnels on any {@link CellGraph} (#423), by drunkard's walk: {@code walkers} start one after another at the
 * stairs up and wander from cell to neighbour, opening the way as they go, until {@code share} of the area that
 * could be opened is open, each walker its equal part of that. A walker that went any way at all would trample one
 * big hall round the stairs, so each step is drawn by weight: a step is likelier the straighter on it is, and
 * the more rock there is round the cell it goes to. So a walker shuns the other tunnels, its own too, and
 * goes back along one, widening nothing, until it finds rock to dig into.
 *
 * <p>A step opens what a disc of the passer's size needs to take it ({@link Footing}) and never a border cell, so
 * every cell walked on can be reached from every other and nothing has to be joined or widened afterwards. The
 * stairs down go on the walked cell the most steps from the stairs up, and the spawns are walked cells too.
 */
public final class DrunkardsWalkGenerator implements Generator {

    /**
     * The most steps all the walkers take, per cell of the graph: many times what any share needs, so a walk always
     * ends.
     */
    private static final int STEPS_PER_CELL = 200;

    /** How far a walker sees, in mean cell sides: it counts the open cells this near to where a step goes. */
    private static final double SIGHT = 5.0;

    /** The power of the share of rock in sight that a step into new ground weighs: how much it shuns other tunnels. */
    private static final double SHYNESS = 8.0;

    /** What a step onto a cell already walked on weighs, where one into solid rock weighs 1. */
    private static final double RETREAD = 0.1;

    /** What a step onto new ground weighs at least, so every cell can be reached. */
    private static final double LEAST = 1e-4;

    /** What is taken off the passer's need, in metres, so rounding doesn't widen a corridor it exactly fits. */
    private static final double ROUNDING = 1e-9;

    /**
     * {@code share}: the part of the area the walkers could open that they do, in (0, 1). {@code walkers}: how many
     * there are, at least 1. {@code straightness}: how much a walker keeps its heading, from 0 (not at all): a step
     * straight on is {@code exp(straightness)} times as likely as one to the side.
     */
    public record Settings(double share, int walkers, double straightness) {
        /** The straightest walk: more leaves a walker no real chance to turn. */
        public static final double MAX_STRAIGHTNESS = 5.0;

        public static final Settings DEFAULT = new Settings(0.25, 4, 3.0);

        public Settings {
            if (!(share > 0.0 && share < 1.0) || walkers < 1) {
                throw new IllegalArgumentException("drunkard's walk: need 0 < share < 1 and walkers >= 1");
            }
            if (!(straightness >= 0.0 && straightness <= MAX_STRAIGHTNESS)) {
                throw new IllegalArgumentException("drunkard's walk: need 0 <= straightness <= " + MAX_STRAIGHTNESS);
            }
        }
    }

    private final Settings settings;

    public DrunkardsWalkGenerator(Settings settings) {
        this.settings = settings;
    }

    @Override
    public String type() {
        return "drunkards-walk";
    }

    /** The settings, then {@code clearance}: the room a disc needs between the stairs. */
    @Override
    public Map<String, Object> params(double need) {
        return Params.start()
                .put("share", settings.share())
                .put("walkers", settings.walkers())
                .put("straightness", settings.straightness())
                .put("clearance", need)
                .toMap();
    }

    /**
     * The walked cells and what was opened round them.
     *
     * @throws IllegalStateException if a disc of radius {@code need} can't go between two cells with room for stairs
     */
    @Override
    public Plan generate(CellGraph graph, Chance chance, double need) {
        Footing footing = new Footing(graph, need - ROUNDING, CaveGenerator.STAIRS_CLEAR);
        List<Integer> stairs = footing.stairs();
        if (stairs.size() < 2) {
            throw new IllegalStateException("drunkard's walk: room for " + stairs.size()
                    + " stairs, two are needed; the area is too small");
        }
        int up = stairs.get(chance.index(stairs.size()));
        Walk walk = new Walk(graph, footing, up, chance);
        for (int walker = 1; walker <= settings.walkers(); walker++) {
            walk.wander(settings.share() * footing.area() * walker / settings.walkers());
        }
        int down = walk.farthestStairs();
        walk.open(footing.landing(down));
        return new Placement(graph, walk.open, walk.walked).between(up, down);
    }

    /** The walkers' progress: what is open, and the cells they have been on. */
    private final class Walk {

        private final CellGraph graph;
        private final Footing footing;
        private final int up;
        private final Chance chance;
        private final BitSet open;
        private final BitSet walked;
        /** Per cell, how many open or border cells are within {@link #sight} of it. */
        private final int[] crowd;
        private final double sight;
        private double area;
        private int stepsLeft;
        /** Whether a cell with room for the stairs down has been walked on. */
        private boolean arrived;

        Walk(CellGraph graph, Footing footing, int up, Chance chance) {
            this.graph = graph;
            this.footing = footing;
            this.up = up;
            this.chance = chance;
            this.open = new BitSet(graph.size());
            this.walked = new BitSet(graph.size());
            this.crowd = new int[graph.size()];
            this.sight = SIGHT * graph.meanSide();
            this.area = 0.0;
            this.stepsLeft = STEPS_PER_CELL * graph.size();
            this.arrived = false;
            IntStream.range(0, graph.size()).filter(graph::onBorder).forEach(this::crowdRound);
            walked.set(up);
            open(footing.landing(up));
        }

        void open(List<Integer> cells) {
            for (int cell : cells) {
                if (!open.get(cell)) {
                    open.set(cell);
                    area += footing.area(cell);
                    crowdRound(cell);
                }
            }
        }

        private void crowdRound(int cell) {
            Position centre = graph.centroid(cell);
            footing.flood(cell, near -> graph.centroid(near).distanceTo(centre) < sight)
                    .forEach(near -> crowd[near]++);
        }

        /**
         * One walker, from the stairs up until {@code goal} square metres are open and the stairs down have a place.
         */
        void wander(double goal) {
            int cell = up;
            Position heading = new Position(0.0, 0.0);
            while (stepsLeft > 0 && (area < goal || !arrived)) {
                stepsLeft--;
                Footing.Step step = draw(cell, heading);
                heading = direction(cell, step.to());
                cell = step.to();
                walked.set(cell);
                open(step.opens());
                arrived |= cell != up && footing.holdsStairs(cell);
            }
        }

        private Footing.Step draw(int cell, Position heading) {
            List<Footing.Step> steps = footing.steps(cell);
            return steps.get(chance.categorical(steps.stream().map(step -> weight(cell, step.to(), heading)).toList()));
        }

        /**
         * How likely a step is: more the nearer it is to straight on, and the more rock there is round where it goes.
         */
        private double weight(int from, int to, Position heading) {
            Position direction = direction(from, to);
            double along = direction.x() * heading.x() + direction.y() * heading.y();
            double rock = Math.max(0.0, 1.0 - crowd[to] / (Math.PI * SIGHT * SIGHT));
            return Math.exp(settings.straightness() * along)
                    * (walked.get(to) ? RETREAD : LEAST + Math.pow(rock, SHYNESS));
        }

        /** The unit vector from one cell's centroid to another's. */
        private Position direction(int from, int to) {
            Position start = graph.centroid(from);
            Position end = graph.centroid(to);
            double length = start.distanceTo(end);
            return new Position((end.x() - start.x()) / length, (end.y() - start.y()) / length);
        }

        /** The walked cell with room for stairs that is the most walked cells from the stairs up. */
        int farthestStairs() {
            int[] steps = new OpenCells(graph, walked).steps(up);
            return walked.stream().filter(cell -> cell != up && footing.holdsStairs(cell)).boxed()
                    .max(Comparator.comparingInt(cell -> steps[cell]))
                    .orElseThrow(() -> new IllegalStateException("drunkard's walk: no place for the stairs down in "
                            + STEPS_PER_CELL + " steps per cell"));
        }
    }
}
