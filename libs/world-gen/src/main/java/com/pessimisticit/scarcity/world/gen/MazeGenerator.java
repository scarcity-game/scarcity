package com.pessimisticit.scarcity.world.gen;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A maze on any {@link CellGraph} (#422): a spanning tree over its {@link Chambers}, carved as
 * passages. Chambers are {@code chamber} mean cell sides apart, so a passage is a few cells wide
 * on every tiling and the walls between are one cell thick.
 *
 * <p>The tree is a <b>recursive backtracker</b> (long winding passages): from a drawn chamber
 * ({@code maze.start}) of the biggest group of chambers joined by doors, go on to a drawn
 * chamber next to the current one not yet visited ({@code maze.step[i]}, drawn only when there
 * are two or more), opening the doors between; where there is none, go back. Then each pair of
 * neighbouring visited chambers that the tree didn't join has its doors opened with probability
 * {@code loops} ({@code maze.loop[a,b]}), which adds loops and leaves fewer dead ends. Passages
 * too narrow for a disc of radius {@code need} are widened ({@link Passages}), as for caves, and
 * the stairs and spawns go where a cave's do ({@link Placement}; {@code maze.stairsUp}): the stairs
 * down at the far end of the maze from the stairs up.
 */
public final class MazeGenerator implements Generator {

    /** The algorithm the tree is made with, in the log. */
    public static final String ALGORITHM = "recursive-backtracker";

    /**
     * {@code chamber}: how far apart the chambers' seeds are, in mean cell sides (at least 3, so a
     * chamber has a core inside its rock). {@code loops}: the chance each pair of neighbouring
     * chambers the tree didn't join is joined too, in [0, 1].
     */
    public record Settings(double chamber, double loops) {
        public static final Settings DEFAULT = new Settings(4.0, 0.1);

        /** The fewest cell sides between chamber seeds. */
        public static final double MIN_CHAMBER = 3.0;

        public Settings {
            if (!(chamber >= MIN_CHAMBER) || !(loops >= 0.0 && loops <= 1.0)) {
                throw new IllegalArgumentException("maze: need chamber >= " + MIN_CHAMBER
                        + " and 0 <= loops <= 1, got " + chamber + ", " + loops);
            }
        }

        /** The settings, as the log has them. */
        Params logged() {
            return Params.start()
                    .put("algorithm", ALGORITHM)
                    .put("chamber", chamber)
                    .put("loops", loops);
        }
    }

    private final Settings settings;

    public MazeGenerator(Settings settings) {
        this.settings = settings;
    }

    @Override
    public String type() {
        return "maze";
    }

    /** The settings, then {@code clearance}: the room a disc needs between the stairs. */
    @Override
    public Map<String, Object> params(double need) {
        return settings.logged().put("clearance", need).map();
    }

    @Override
    public Plan generate(CellGraph graph, Recorder recorder, double need) {
        Chambers chambers = new Chambers(graph, settings.chamber() * Chambers.meanSide(graph));
        if (chambers.size() < 2) {
            throw new IllegalStateException("maze: " + chambers.size() + " chamber(s) fit; the area is too small");
        }
        BitSet open = carve(chambers, recorder);
        BitSet region = Passages.widen(graph, open, need, roomiest(graph, chambers, open));
        Placement placement = new Placement(graph, open, region);
        if (!placement.fits()) {
            throw new IllegalStateException("maze: no room for two stairs " + CaveGenerator.STAIRS_CLEAR
                    + " m from every wall; the chambers are too small");
        }
        return placement.place(recorder, "maze.stairsUp");
    }

    /**
     * Per open chamber, the cell of its core farthest from every wall: what {@link Passages} joins,
     * leaving the nooks a disc can't reach as they are.
     */
    private static BitSet roomiest(CellGraph graph, Chambers chambers, BitSet open) {
        double[] clearance = Clearance.of(graph, open);
        BitSet roomiest = new BitSet(graph.size());
        for (int k = 0; k < chambers.size(); k++) {
            BitSet core = chambers.core(k);
            core.and(open);
            core.stream().boxed().max(Comparator.comparingDouble(c -> clearance[c])).ifPresent(roomiest::set);
        }
        return roomiest;
    }

    /** The open cells: the visited chambers' cores, the tree's doors and the loops' doors. */
    BitSet carve(Chambers chambers, Recorder recorder) {
        List<Integer> group = biggestGroup(chambers);
        int start = group.get(recorder.index("maze.start", group.size()));
        Set<Chambers.Pair> tree = backtrack(chambers, start, recorder);
        BitSet open = new BitSet();
        for (int k : group) {
            open.or(chambers.core(k));
        }
        Set<Integer> visited = new HashSet<>(group);
        for (Chambers.Pair pair : chambers.pairs()) {
            if (!visited.contains(pair.a())) {
                continue;
            }
            if (tree.contains(pair)
                    || recorder.bernoulli("maze.loop[" + pair.a() + "," + pair.b() + "]", settings.loops())) {
                open.or(chambers.doors(pair));
            }
        }
        return open;
    }

    /** The tree's pairs: a recursive backtracker from {@code start}, with an explicit stack. */
    static Set<Chambers.Pair> backtrack(Chambers chambers, int start, Recorder recorder) {
        Set<Chambers.Pair> tree = new HashSet<>();
        BitSet visited = new BitSet(chambers.size());
        Deque<Integer> stack = new ArrayDeque<>();
        visited.set(start);
        stack.push(start);
        int step = 0;
        while (!stack.isEmpty()) {
            int current = stack.peek();
            List<Integer> next = chambers.neighbours(current).stream().filter(k -> !visited.get(k)).toList();
            if (next.isEmpty()) {
                stack.pop();
                continue;
            }
            int chosen = next.size() == 1 ? next.getFirst()
                    : next.get(recorder.index("maze.step[" + step++ + "]", next.size()));
            tree.add(current < chosen ? new Chambers.Pair(current, chosen) : new Chambers.Pair(chosen, current));
            visited.set(chosen);
            stack.push(chosen);
        }
        return tree;
    }

    /** The chambers of the biggest group joined by doors (the first, on a tie), in order. */
    static List<Integer> biggestGroup(Chambers chambers) {
        BitSet seen = new BitSet(chambers.size());
        List<Integer> biggest = List.of();
        for (int k = 0; k < chambers.size(); k++) {
            if (seen.get(k)) {
                continue;
            }
            List<Integer> group = new ArrayList<>();
            Deque<Integer> queue = new ArrayDeque<>(List.of(k));
            seen.set(k);
            while (!queue.isEmpty()) {
                int c = queue.poll();
                group.add(c);
                for (int n : chambers.neighbours(c)) {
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
}
