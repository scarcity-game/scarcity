package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.ConvexOutline;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Segment;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Takes the small pieces a cut left along a {@link Patch}'s edge ({@link Seam}). Short edges of the cells there are
 * closed up, and a small cell joins a neighbour on its own side of the line where the two make a convex cell, along
 * the longest edge they share, or is cut anew with one or two neighbours. One that none of this helps has a vertex
 * shifted to give it room, or is closed up. The line stays where it is.
 */
final class Mending {

    /** Below this area, in cell sides squared, a cell at the seam is small. */
    private static final double SMALL = 0.35;
    /** Above this area, in cell sides squared, a joined cell is big. */
    private static final double BIG = 1.7;
    /** Below this length, in cell sides, an edge at the seam is closed up. */
    private static final double SHORT = 0.15;

    /** Rounds of mending at most; a round changes something or is the last, and a few are enough. */
    private static final int ROUNDS = 50;
    /** How far a small cell's vertex is tried away from where it is, in cell sides. */
    private static final double[] SHIFTS = {0.15, 0.3, 0.45};
    /** The directions it is tried in. */
    private static final int WAYS = 8;

    private final Patch patch;
    private final double side;
    private final Patchwork patchwork;
    /** The cells inside the patch are those numbered from here on. */
    private final int inside;

    /** For {@code patchwork}, its cells from number {@code inside} on the patch's. */
    Mending(Patch patch, double side, Patchwork patchwork, int inside) {
        this.patch = patch;
        this.side = side;
        this.patchwork = patchwork;
        this.inside = inside;
    }

    /** The cells, mended. */
    List<List<Position>> mend() {
        boolean changed = true;
        for (int round = 0; changed && round < ROUNDS; round++) {
            changed = closeShortEdges();
            changed |= joinSmall();
            if (!changed) {
                changed = shiftSmall() || closeSmall();
            }
        }
        dropStraight();
        return patchwork.cells();
    }

    private boolean closeShortEdges() {
        boolean changed = false;
        for (int cell = 0; cell < patchwork.size(); cell++) {
            List<Position> polygon = patchwork.cell(cell);
            if (polygon == null || !atSeam(polygon)) {
                continue;
            }
            for (Segment edge : new ConvexOutline(polygon).edges()) {
                if (edge.length() < SHORT * side && close(edge)) {
                    changed = true;
                    break;
                }
            }
        }
        return changed;
    }

    /** Makes the edge's ends one, whichever of them can move to the other. */
    private boolean close(Segment edge) {
        Segment either = edge.undirected();
        return close(either.from(), either.to()) || close(either.to(), either.from());
    }

    /** Moves {@code from} onto {@code to}, if it may leave where it is: the line and its corners stay. */
    private boolean close(Position from, Position to) {
        boolean stays = patch.corners().contains(from) || patch.onEdge(from) && !patch.along(from, to);
        return !stays && patchwork.move(from, to, polygon -> polygon.size() < 3);
    }

    private double area(int cell) {
        return new ConvexOutline(patchwork.cell(cell)).area();
    }

    private boolean small(int cell) {
        return patchwork.cell(cell) != null && area(cell) < SMALL * side * side && atSeam(patchwork.cell(cell));
    }

    private boolean atSeam(List<Position> polygon) {
        return polygon.stream().anyMatch(patch::onEdge);
    }

    /** The small cells, the smallest first. */
    private List<Integer> smallCells() {
        List<Integer> small = new ArrayList<>();
        for (int cell = 0; cell < patchwork.size(); cell++) {
            if (small(cell)) {
                small.add(cell);
            }
        }
        small.sort(Comparator.comparingDouble(this::area));
        return small;
    }

    private boolean joinSmall() {
        boolean changed = false;
        for (int cell : smallCells()) {
            changed |= small(cell) && join(cell);
        }
        return changed;
    }

    /**
     * What a small cell and the {@code others} beside it can be instead: one cell ({@code second} null) or two cut
     * another way, {@code least} the area of the smaller, {@code shared} the length of what they share now.
     */
    private record Remake(List<Integer> others, List<Position> first, List<Position> second, double least,
            double shared) {
    }

    /** Joins the cell to a neighbour, or cuts it anew with one or two of them. */
    private boolean join(int cell) {
        List<Integer> neighbours = neighbours(cell);
        List<List<Integer>> pairs = new ArrayList<>();
        List<List<Integer>> triples = new ArrayList<>();
        for (int i = 0; i < neighbours.size(); i++) {
            pairs.add(List.of(neighbours.get(i)));
            for (int j = i + 1; j < neighbours.size(); j++) {
                triples.add(List.of(neighbours.get(i), neighbours.get(j)));
            }
        }
        return apply(cell, best(cell, pairs).or(() -> best(cell, triples)).orElse(null));
    }

    /**
     * The best of the cell's remakes with one of the {@code groups}: first a union of a fair size, then two cells
     * neither of them small, then any union, then two cells the smaller of which is bigger than this one.
     */
    private Optional<Remake> best(int cell, List<List<Integer>> groups) {
        List<Remake> unions = new ArrayList<>();
        List<Remake> recuts = new ArrayList<>();
        groups.forEach(others -> remake(cell, others, unions, recuts));
        Comparator<Remake> longest = Comparator.comparingDouble(Remake::shared);
        Comparator<Remake> evenest = Comparator.comparingDouble(Remake::least);
        return unions.stream().filter(union -> union.least() <= BIG * side * side).max(longest)
                .or(() -> recuts.stream().filter(recut -> recut.least() >= SMALL * side * side).max(evenest))
                .or(() -> unions.stream().max(longest))
                .or(() -> recuts.stream().filter(recut -> recut.least() > area(cell)).max(evenest));
    }

    private boolean apply(int cell, Remake remake) {
        if (remake == null) {
            return false;
        }
        remake.others().forEach(other -> patchwork.set(other, null));
        patchwork.set(cell, remake.first());
        if (remake.second() != null) {
            patchwork.set(remake.others().getFirst(), remake.second());
        }
        return true;
    }

    /** The cells on the same side of the line that share a vertex with the cell. */
    private List<Integer> neighbours(int cell) {
        return patchwork.cell(cell).stream().flatMap(vertex -> patchwork.holders(vertex).stream())
                .filter(other -> other != cell && other >= inside == cell >= inside)
                .distinct().toList();
    }

    /** Adds what the cells could be instead, if their union has one outline: it, or two cuts of it. */
    private void remake(int cell, List<Integer> others, List<Remake> unions, List<Remake> recuts) {
        List<Segment> edges = new ArrayList<>(new ConvexOutline(patchwork.cell(cell)).edges());
        others.forEach(other -> edges.addAll(new ConvexOutline(patchwork.cell(other)).edges()));
        Set<Segment> all = new HashSet<>(edges);
        List<Segment> rim = edges.stream().filter(edge -> !all.contains(edge.reversed())).toList();
        double shared = (edges.stream().mapToDouble(Segment::length).sum()
                - rim.stream().mapToDouble(Segment::length).sum()) / 2;
        List<Position> ring = shared > 0.0 ? loop(rim) : null;
        if (ring == null) {
            return;
        }
        if (Patchwork.convex(ring)) {
            unions.add(new Remake(others, ring, null, new ConvexOutline(ring).area(), shared));
        } else {
            recut(others, ring, shared, recuts);
        }
    }

    /** Adds every way to cut the {@code ring} into two convex cells between two of its vertices. */
    private static void recut(List<Integer> others, List<Position> ring, double shared, List<Remake> recuts) {
        for (int from = 0; from < ring.size(); from++) {
            for (int to = from + 2; to < ring.size(); to++) {
                List<Position> one = ring.subList(from, to + 1);
                List<Position> two = new ArrayList<>(ring.subList(to, ring.size()));
                two.addAll(ring.subList(0, from + 1));
                if (Patchwork.convex(one) && Patchwork.convex(two) && clear(ring, ring.get(from), ring.get(to))) {
                    double least = Math.min(new ConvexOutline(one).area(), new ConvexOutline(two).area());
                    recuts.add(new Remake(others, List.copyOf(one), List.copyOf(two), least, shared));
                }
            }
        }
    }

    /** Whether no other vertex of the {@code ring} is on the cut, where one of the two cells would miss it. */
    private static boolean clear(List<Position> ring, Position from, Position to) {
        Segment cut = new Segment(from, to);
        return ring.stream().allMatch(vertex -> vertex.equals(from) || vertex.equals(to)
                || cut.distance(vertex) > Patch.ON_LINE);
    }

    /** The one loop the edges make, from the first; null when they make no single loop. */
    private static List<Position> loop(List<Segment> edges) {
        List<Position> loop = new ArrayList<>(edges.size());
        Position at = edges.getFirst().from();
        for (int i = 0; i < edges.size(); i++) {
            loop.add(at);
            Position from = at;
            at = edges.stream().filter(edge -> edge.from().equals(from)).map(Segment::to).findFirst().orElse(null);
            if (at == null || at.equals(edges.getFirst().from()) && i < edges.size() - 1) {
                return null;
            }
        }
        return at.equals(edges.getFirst().from()) ? loop : null;
    }

    /**
     * Moves one vertex of one small cell to where the smallest of the cells that have it is bigger than it was: along
     * the line when it is on it, never from a corner.
     */
    private boolean shiftSmall() {
        return smallCells().stream().anyMatch(cell -> patchwork.cell(cell).stream().anyMatch(this::shift));
    }

    private boolean shift(Position vertex) {
        if (patch.corners().contains(vertex) || patchwork.onBox(vertex)) {
            return false;
        }
        List<Integer> cells = List.copyOf(patchwork.holders(vertex));
        Position best = null;
        double least = cells.stream().mapToDouble(this::area).min().orElseThrow();
        for (Position target : targets(vertex)) {
            double area = leastAfter(cells, vertex, target);
            if (area > least + side * side * 0.01) {
                least = area;
                best = target;
            }
        }
        return best != null && patchwork.move(vertex, best, _ -> false);
    }

    /** The area of the smallest of the {@code cells} with {@code vertex} at {@code target}; 0 if one isn't convex. */
    private double leastAfter(List<Integer> cells, Position vertex, Position target) {
        double least = Double.POSITIVE_INFINITY;
        for (int cell : cells) {
            List<Position> polygon = new ArrayList<>(patchwork.cell(cell));
            polygon.replaceAll(at -> at.equals(vertex) ? target : at);
            if (!Patchwork.convex(polygon)) {
                return 0.0;
            }
            least = Math.min(least, new ConvexOutline(polygon).area());
        }
        return least;
    }

    /** Where a vertex may be tried: round it, or for one on the line at the same distances along it. */
    private List<Position> targets(Position vertex) {
        List<Position> targets = new ArrayList<>();
        Segment edge = patch.onEdge(vertex) ? patch.nearestEdge(vertex) : null;
        for (double shift : SHIFTS) {
            for (int way = 0; way < WAYS; way++) {
                Position target = vertex.toward(2 * Math.PI * way / WAYS, shift * side);
                targets.add(edge == null ? target : edge.nearest(target));
            }
        }
        return targets;
    }

    /** Closes up one small cell that joins nothing, by its shortest edge that can close. */
    private boolean closeSmall() {
        for (int cell : smallCells()) {
            List<Segment> edges = new ArrayList<>(new ConvexOutline(patchwork.cell(cell)).edges());
            edges.sort(Comparator.comparingDouble(Segment::length));
            if (edges.stream().anyMatch(this::close)) {
                return true;
            }
        }
        return false;
    }

    /** Takes out the vertices only one cell has that lie on the straight line between their neighbours. */
    private void dropStraight() {
        for (int cell = 0; cell < patchwork.size(); cell++) {
            List<Position> polygon = patchwork.cell(cell);
            if (polygon == null) {
                continue;
            }
            List<Position> kept = new ArrayList<>(polygon);
            polygon.stream().filter(this::loose).forEach(vertex -> drop(kept, vertex));
            if (kept.size() < polygon.size()) {
                patchwork.set(cell, kept);
            }
        }
    }

    private boolean loose(Position vertex) {
        return patchwork.holders(vertex).size() == 1 && !patch.corners().contains(vertex);
    }

    /** Takes {@code vertex} out of the polygon if it is on the straight line between its neighbours. */
    private static void drop(List<Position> polygon, Position vertex) {
        int at = polygon.indexOf(vertex);
        Position before = polygon.get((at + polygon.size() - 1) % polygon.size());
        Position after = polygon.get((at + 1) % polygon.size());
        if (new Segment(before, after).distance(vertex) < Patch.ON_LINE) {
            polygon.remove(at);
        }
    }
}
