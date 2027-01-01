package com.pessimisticit.scarcity.pathfinding;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Fixed;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * The path of straight legs for a circle from where it is to a point, round every obstacle of the
 * area: an entity with a shape that doesn't {@code overlap}, walls among them (docs/areas.md,
 * "Shapes", "Cells").
 *
 * <ol>
 * <li>If the straight leg is clear, it is the path.</li>
 * <li>Else A* over the floor cells ({@link CellSearch}), within a budget of cells expanded: round the
 * cells of whatever is {@link Fixed}, however far off, or the way would change on nearing it; if there
 * is none, as if that were another mover, since a cell may have room beside it.</li>
 * <li>String-pulling through the corridor's openings ({@link Funnel}), each corner rounded at the
 * mover's radius plus {@link #MARGIN} ({@link Rounding}).</li>
 * <li>Every leg is checked with {@code Contacts.first} ({@link Probe}); one that isn't clear (a
 * corner the funnel didn't turn round, another mover) is mended by a visibility graph over the
 * obstacles near it, and left as it is if that finds nothing: the {@code step} is cut short and
 * the caller plans again.</li>
 * </ol>
 *
 * <p>An area with no cells (made before #353) is searched with a visibility graph over all its
 * obstacles, as before. Other movers count where they are now; the caller plans again each turn.
 */
public final class Pathfinder {

    /** How much further than its radius a path keeps the mover from obstacles' corners, in m. */
    public static final double MARGIN = 0.05;

    /**
     * How much further than its radius a path keeps the mover's centre from a corner where nothing is as clear as the
     * radius plus {@link #MARGIN}: 0.6 of it.
     */
    static final double TIGHT = MARGIN * 0.6;

    /**
     * How a search is bounded: at most {@code budget} cells expanded (then there is no path);
     * other movers' cells are not entered within {@code near} cells of the start, and cost
     * {@code crowding} metres more each beyond, as the mover may be gone by then.
     */
    public record Settings(int budget, int near, double crowding) {

        public static final Settings DEFAULT = new Settings(5000, 3, 2.0);

        public Settings {
            if (budget < 1 || near < 0 || !(crowding >= 0.0)) {
                throw new IllegalArgumentException("budget >= 1, near >= 0 and crowding >= 0, got " + budget
                        + ", " + near + ", " + crowding);
            }
        }
    }

    private final AreaView areaView;
    private final Probe probe;
    private final Settings settings;

    /** A search of {@code areaView} for the entity {@code moverId}, with the default bounds. */
    public Pathfinder(AreaView areaView, String moverId) {
        this(areaView, moverId, Settings.DEFAULT);
    }

    public Pathfinder(AreaView areaView, String moverId, Settings settings) {
        this.areaView = areaView;
        this.probe = Probe.of(areaView, moverId);
        this.settings = settings;
    }

    /**
     * The waypoints from the mover's position to {@code to}: each one the end of a leg, the last one
     * {@code to}, the mover's position not among them. Empty when the mover can't reach {@code to} (or the
     * budget ran out); an empty list when it is there. In an area with cells, whoever stands there is not in the
     * way: the last leg ends in it.
     */
    public Optional<List<Position>> path(Position to) {
        return plan(to).path();
    }

    /**
     * The shortest way to {@code to} round whatever is near the straight leg there, walls and creatures, by a
     * visibility graph and not the floor's cells: for a short hop in a crowd, where the cells are too coarse and lead
     * far round a gap the mover fits through. Empty when there is none; the last leg is checked as {@link #path}'s.
     */
    public Optional<List<Position>> hop(Position to) {
        Position from = probe.mover().position();
        if (!from.equals(to) && probe.clear(from, to, true)) {
            return Optional.of(List.of(to));
        }
        return new Mender(probe).round(from, to);
    }

    /**
     * The area without the creatures the mover would touch at {@code to}. As obstacles they would shut the cells round
     * them, and so the near side of the very one walked to; the same area if there are none.
     */
    private AreaView withoutThoseAt(Position to) {
        List<Entity> there = obstacles(areaView.entities(), probe.moverId())
                .filter(entity -> !(entity instanceof Fixed)
                        && entity.position().distanceTo(to) < entity.shape().extent() + probe.radius())
                .toList();
        if (there.isEmpty()) {
            return areaView;
        }
        Map<String, Entity> others = new HashMap<>(areaView.entities());
        others.values().removeAll(there);
        return AreaView.of(areaView.areaId(), areaView.area(), others, areaView.cells());
    }

    /** How a path was found: by which {@code way}, the cells expanded, and the legs mended. */
    record Plan(Optional<List<Position>> path, Way way, int expanded, int mended) {
    }

    /** How a plan was made. */
    enum Way { STRAIGHT, CELLS, NO_CELLS }

    /** Every entity of {@code entities} that stops a mover, but the mover. */
    static Stream<Entity> obstacles(Map<String, Entity> entities, String moverId) {
        return entities.entrySet().stream().filter(entry -> stops(entry.getKey(), entry.getValue(), moverId))
                .map(Map.Entry::getValue);
    }

    /** Whether {@code entity} stops the mover {@code moverId}: another one, with a shape that doesn't overlap. */
    static boolean stops(String id, Entity entity, String moverId) {
        return entity.shape() != null && !entity.overlap() && !id.equals(moverId);
    }

    /** The plan behind {@link #path}. */
    Plan plan(Position to) {
        Position from = probe.mover().position();
        if (from.equals(to)) {
            return new Plan(Optional.of(List.of()), Way.STRAIGHT, 0, 0);
        }
        if (probe.clear(from, to, true)) {
            return new Plan(Optional.of(List.of(to)), Way.STRAIGHT, 0, 0);
        }
        if (areaView.cells().isEmpty()) {
            return new Plan(new VisibilityGraph(probe).search(from, to, true), Way.NO_CELLS, 0, 0);
        }
        AreaView others = withoutThoseAt(to);
        if (others != areaView) {
            return new Pathfinder(others, probe.moverId(), settings).plan(to);
        }
        return cellPlan(new FloorGraph(areaView.cells()), from, to);
    }

    private Plan cellPlan(FloorGraph graph, Position from, Position to) {
        int start = graph.locate(from);
        int goal = graph.locate(to);
        if (start < 0 || goal < 0) {
            return new Plan(Optional.empty(), Way.CELLS, 0, 0);
        }
        double clearance = probe.radius() + MARGIN;
        CellSearch cells = cells(graph, clearance, occupants(graph, clearance, Fixed.class::isInstance));
        Optional<CellSearch.Corridor> corridor = cells.search(start, goal, from, to);
        if (corridor.isEmpty() && !cells.refused().isEmpty()) {
            cells = cells(graph, clearance, new int[graph.size()]);
            corridor = cells.search(start, goal, from, to);
        }
        if (corridor.isEmpty()) {
            return new Plan(Optional.empty(), Way.CELLS, cells.expanded(), 0);
        }
        Erosion erosion = new Erosion(graph, clearance, probe.radius() + TIGHT, cells.refused().stream().distinct()
                .map(graph::polygon).toList());
        Mender mender = new Mender(probe);
        List<Position> path = mender.mend(from, pulled(new Funnel(corridor.get(), erosion, from, to), from));
        return new Plan(Optional.of(path), Way.CELLS, cells.expanded(), mender.mended());
    }

    /** The waypoints after {@code from} of the path {@code funnel} pulls tight, rounded at its corners. */
    private List<Position> pulled(Funnel funnel, Position from) {
        return new Refiner(probe).refine(from,
                straightened(funnel.pull()).stream().map(Rounding.Circle::of).toList());
    }

    /** A search that enters no cell with any of the {@code fixed} in reach. */
    private CellSearch cells(FloorGraph graph, double clearance, int[] fixed) {
        boolean[] shut = new boolean[fixed.length];
        for (int cell = 0; cell < shut.length; cell++) {
            shut[cell] = fixed[cell] > 0;
        }
        return new CellSearch(graph, probe.radius(), settings, occupants(graph, clearance, _ -> true), shut);
    }

    /**
     * How many obstacles of a {@code kind} each floor cell has in reach: those whose position is in a floor
     * cell (walls are in their own), counted in every floor cell within their extent plus the
     * clearance of them.
     */
    private int[] occupants(FloorGraph graph, double clearance, Predicate<Entity> kind) {
        int[] counts = new int[graph.size()];
        obstacles(probe.entities(), probe.moverId()).filter(kind).forEach(obstacle -> {
            int home = graph.containing(obstacle.position());
            if (home >= 0) {
                spread(graph, home, obstacle.position(), obstacle.shape().extent() + clearance, counts);
            }
        });
        return counts;
    }

    private static void spread(FloorGraph graph, int home, Position at, double reach, int[] counts) {
        Set<Integer> seen = new HashSet<>();
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        queue.add(home);
        seen.add(home);
        while (!queue.isEmpty()) {
            int cell = queue.poll();
            counts[cell]++;
            for (int link = graph.firstLink(cell); link < graph.endLink(cell); link++) {
                int next = graph.neighbour(link);
                if (seen.add(next) && FloorGraph.distance(graph.polygon(next), at) < reach) {
                    queue.add(next);
                }
            }
        }
    }

    /**
     * The bends without those at a vertex where only floor cells meet that the mover can cut
     * straight past: the corridor's shape bent the path there, not a wall.
     */
    private List<Funnel.Bend> straightened(List<Funnel.Bend> bends) {
        List<Funnel.Bend> out = new ArrayList<>(bends);
        for (int i = out.size() - 2; i >= 1; i--) {
            Funnel.Bend bend = out.get(i);
            if (bend.corner() == null && cuttable(out.get(i - 1), out.get(i + 1), i + 1 == out.size() - 1)) {
                out.remove(i);
            }
        }
        return out;
    }

    /** Whether the tangent from round {@code start} to round {@code end} is clear. */
    private boolean cuttable(Funnel.Bend start, Funnel.Bend end, boolean last) {
        Rounding.Tangent tangent = Rounding.Circle.of(start).tangentTo(Rounding.Circle.of(end));
        return probe.clear(tangent.leave(), tangent.arrive(), last);
    }
}
