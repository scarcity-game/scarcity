package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.IntStream;

/**
 * A {@link CellGraph} cut into chambers (#422), a coarser graph a maze is carved over so that its
 * passages are several cells wide, whatever the tiling. Nothing here is drawn.
 *
 * <ol>
 * <li><b>Seeds:</b> the cells that aren't on the border, taken in order of their centroids (by y,
 * then x) when they are at least {@code spacing} from every seed taken before.</li>
 * <li><b>Chambers:</b> each such cell belongs to the seed nearest it along the cells (each step
 * the distance between centroids), so a chamber is joined even in an outline that isn't
 * convex.</li>
 * <li><b>Walls between them:</b> of two cells that touch (share a vertex) and lie in different
 * chambers, the one farther from its own seed is rock (on a tie, the higher numbered), so no
 * open cell of one chamber touches an open cell of another, not even at a corner, and the rock
 * between is about one cell thick.</li>
 * <li><b>Cores:</b> a chamber's other cells joined to its seed. Cells of a chamber cut off from
 * its seed stay rock.</li>
 * <li><b>Doors:</b> the rock between two chambers: the rock cells of either that touch a
 * cell of the other, and no core of a third. Two chambers are neighbours when
 * opening their doors joins their cores; then the rock between them is gone, all of it, so the
 * way through is as wide as the chambers meet.</li>
 * </ol>
 */
final class Chambers {

    private final CellGraph graph;
    private final List<Integer> seeds;
    private final List<BitSet> cores;
    private final SortedMap<Pair, BitSet> doors;
    private final List<List<Integer>> neighbours;
    private final List<List<Integer>> touching;

    /** Two chambers, the lower first. */
    record Pair(int a, int b) implements Comparable<Pair> {

        @Override
        public int compareTo(Pair other) {
            return a != other.a ? Integer.compare(a, other.a) : Integer.compare(b, other.b);
        }
    }

    Chambers(CellGraph graph, double spacing) {
        this.graph = graph;
        this.seeds = seeds(graph, spacing);
        this.touching = touching(graph);
        int[] owner = new int[graph.size()];
        double[] fromSeed = new double[graph.size()];
        assign(owner, fromSeed);
        BitSet rock = between(owner, fromSeed);
        this.cores = cores(owner, rock);
        this.doors = doors(owner, rock);
        this.neighbours = new ArrayList<>();
        seeds.forEach(seed -> neighbours.add(new ArrayList<>()));
        for (Pair pair : doors.keySet()) {
            neighbours.get(pair.a()).add(pair.b());
            neighbours.get(pair.b()).add(pair.a());
        }
        neighbours.forEach(chamberNeighbours -> chamberNeighbours.sort(Comparator.naturalOrder()));
    }

    /** How many chambers there are. */
    int size() {
        return seeds.size();
    }

    /** Chamber {@code chamber}'s seed cell, in its core. */
    int seed(int chamber) {
        return seeds.get(chamber);
    }

    /** Chamber {@code chamber}'s open cells. */
    BitSet core(int chamber) {
        return (BitSet) cores.get(chamber).clone();
    }

    /** Every pair of chambers with doors between them, in order. */
    List<Pair> pairs() {
        return List.copyOf(doors.keySet());
    }

    /** The cells that join the pair's chambers when opened. */
    BitSet doors(Pair pair) {
        return (BitSet) doors.get(pair).clone();
    }

    /** The chambers with doors to {@code chamber}, in order. */
    List<Integer> neighbours(int chamber) {
        return List.copyOf(neighbours.get(chamber));
    }

    /** The chambers of the biggest group joined by doors (the first, on a tie), in order. */
    List<Integer> biggestGroup() {
        BitSet seen = new BitSet(size());
        List<Integer> biggest = List.of();
        for (int k = 0; k < size(); k++) {
            if (seen.get(k)) {
                continue;
            }
            List<Integer> group = new ArrayList<>();
            Deque<Integer> queue = new ArrayDeque<>(List.of(k));
            seen.set(k);
            while (!queue.isEmpty()) {
                int chamber = queue.poll();
                group.add(chamber);
                for (int n : neighbours(chamber)) {
                    if (!seen.get(n)) {
                        seen.set(n);
                        queue.add(n);
                    }
                }
            }
            if (group.size() > biggest.size()) {
                biggest = group.stream().sorted().toList();
            }
        }
        return biggest;
    }

    static double area(List<Position> polygon) {
        double twice = 0.0;
        for (int i = 0; i < polygon.size(); i++) {
            Position firstVertex = polygon.get(i);
            Position nextVertex = polygon.get((i + 1) % polygon.size());
            twice += firstVertex.x() * nextVertex.y() - nextVertex.x() * firstVertex.y();
        }
        return Math.abs(twice) / 2;
    }

    private static List<Integer> seeds(CellGraph graph, double spacing) {
        List<Integer> order = IntStream.range(0, graph.size()).filter(cell -> !graph.onBorder(cell)).boxed()
                .sorted(Comparator.<Integer>comparingDouble(cell -> graph.centroid(cell).y())
                        .thenComparingDouble(cell -> graph.centroid(cell).x()))
                .toList();
        List<Integer> seeds = new ArrayList<>();
        for (int cell : order) {
            Position centroid = graph.centroid(cell);
            if (seeds.stream().allMatch(seed -> graph.centroid(seed).distanceTo(centroid) >= spacing)) {
                seeds.add(cell);
            }
        }
        return seeds;
    }

    /**
     * Each non-border cell's chamber ({@code -1} on the border) and its distance along the cells from that chamber's
     * seed.
     */
    private void assign(int[] owner, double[] fromSeed) {
        Arrays.fill(owner, -1);
        Arrays.fill(fromSeed, Double.POSITIVE_INFINITY);
        record Step(int cell, int chamber, double distance) {
        }
        PriorityQueue<Step> queue = new PriorityQueue<>(Comparator.comparingDouble(Step::distance)
                .thenComparingInt(Step::chamber).thenComparingInt(Step::cell));
        for (int k = 0; k < seeds.size(); k++) {
            queue.add(new Step(seeds.get(k), k, 0.0));
        }
        while (!queue.isEmpty()) {
            Step step = queue.poll();
            if (owner[step.cell()] >= 0) {
                continue;
            }
            owner[step.cell()] = step.chamber();
            fromSeed[step.cell()] = graph.centroid(step.cell()).distanceTo(graph.centroid(seeds.get(step.chamber())));
            for (int n : graph.neighbours(step.cell())) {
                if (owner[n] < 0 && !graph.onBorder(n)) {
                    queue.add(new Step(n, step.chamber(),
                            step.distance() + graph.centroid(step.cell()).distanceTo(graph.centroid(n))));
                }
            }
        }
    }

    /** The rock between chambers: of each two neighbours in different chambers, the one farther from its seed. */
    private BitSet between(int[] owner, double[] fromSeed) {
        BitSet rock = new BitSet(graph.size());
        for (int c = 0; c < graph.size(); c++) {
            if (owner[c] < 0) {
                continue;
            }
            for (int n : touching.get(c)) {
                if (owner[n] >= 0 && owner[n] != owner[c] && farther(c, n, fromSeed)) {
                    rock.set(c);
                }
            }
        }
        return rock;
    }

    private static boolean farther(int cell, int neighbour, double[] fromSeed) {
        return fromSeed[cell] > fromSeed[neighbour] || fromSeed[cell] == fromSeed[neighbour] && cell > neighbour;
    }

    private List<BitSet> cores(int[] owner, BitSet rock) {
        List<BitSet> cores = new ArrayList<>();
        for (int k = 0; k < seeds.size(); k++) {
            BitSet mine = new BitSet(graph.size());
            for (int c = 0; c < graph.size(); c++) {
                if (owner[c] == k && !rock.get(c)) {
                    mine.set(c);
                }
            }
            cores.add(new OpenCells(graph, mine).reachable(seeds.get(k)));
        }
        return cores;
    }

    /**
     * Per pair of chambers whose cores it joins, the rock between them: the rock cells of either
     * that share an edge with a cell of the other, but none with the core of a third (opening one
     * of those would join that chamber too).
     */
    private SortedMap<Pair, BitSet> doors(int[] owner, BitSet rock) {
        int[] core = new int[graph.size()];
        Arrays.fill(core, -1);
        for (int k = 0; k < cores.size(); k++) {
            int chamber = k;
            cores.get(k).stream().forEach(member -> core[member] = chamber);
        }
        SortedMap<Pair, BitSet> between = new TreeMap<>();
        for (int c = rock.nextSetBit(0); c >= 0; c = rock.nextSetBit(c + 1)) {
            int mine = owner[c];
            for (int n : touching.get(c)) {
                int theirs = owner[n];
                if (theirs >= 0 && theirs != mine && onlyTouches(c, mine, theirs, core)) {
                    between.computeIfAbsent(mine < theirs ? new Pair(mine, theirs) : new Pair(theirs, mine),
                            pair -> new BitSet(graph.size())).set(c);
                }
            }
        }
        between.entrySet().removeIf(entry -> !joins(entry.getKey(), entry.getValue()));
        return between;
    }

    /** The cells that share a vertex with each cell, border cells too, in order. */
    private static List<List<Integer>> touching(CellGraph graph) {
        Map<Position, List<Integer>> at = new HashMap<>();
        for (int c = 0; c < graph.size(); c++) {
            for (Position v : graph.polygon(c)) {
                at.computeIfAbsent(v, key -> new ArrayList<>()).add(c);
            }
        }
        List<List<Integer>> touching = new ArrayList<>();
        for (int c = 0; c < graph.size(); c++) {
            int cell = c;
            touching.add(graph.polygon(c).stream()
                    .flatMap(vertex -> at.get(vertex).stream())
                    .filter(other -> other != cell)
                    .distinct()
                    .sorted()
                    .toList());
        }
        return touching;
    }

    /** Whether the cell touches no core but those of chambers {@code first} and {@code second}. */
    private boolean onlyTouches(int cell, int first, int second, int[] core) {
        return touching.get(cell).stream()
                .allMatch(other -> core[other] < 0 || core[other] == first || core[other] == second);
    }

    /** Whether opening the doors joins the pair's cores. */
    private boolean joins(Pair pair, BitSet doors) {
        BitSet open = (BitSet) doors.clone();
        open.or(cores.get(pair.a()));
        open.or(cores.get(pair.b()));
        return new OpenCells(graph, open).reachable(seeds.get(pair.a())).get(seeds.get(pair.b()));
    }
}
