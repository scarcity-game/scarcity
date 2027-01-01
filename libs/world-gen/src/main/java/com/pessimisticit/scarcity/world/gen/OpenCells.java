package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.ConvexOutline;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Shape;
import com.pessimisticit.scarcity.world.model.mesh.CellMesh;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * The open cells of a {@link CellGraph}, the others rock: what a generator digs and an area is
 * made of. It holds the set it is given, not a copy: {@link #connect} and {@link #widen} dig into
 * it, and what the caller changes in it is seen here.
 */
final class OpenCells {

    /** More than rounding puts a distance out by, in metres. */
    private static final double ROUNDING = 1e-9;

    private final CellGraph cellGraph;
    private final BitSet open;

    OpenCells(CellGraph cellGraph, BitSet open) {
        this.cellGraph = cellGraph;
        this.open = open;
    }

    /**
     * {@link CellGraph#walls}: one wall outline (the {@code wall} prototype, no material yet) per
     * solid cell that touches an open cell, in cell order.
     */
    List<Entity> walls() {
        List<Entity> walls = new ArrayList<>();
        for (List<Position> polygon : rim()) {
            walls.add(Prototypes.standard().get("wall").withPolygon(polygon));
        }
        return walls;
    }

    /** The polygons of {@link #walls}, in a grid. */
    PolygonGrid wallGrid() {
        List<List<Position>> walls = rim();
        double sizes = 0.0;
        for (List<Position> wall : walls) {
            Shape.BoundingBox box = Shape.BoundingBox.around(wall);
            sizes += Math.max(box.width(), box.height());
        }
        return new PolygonGrid(walls, walls.isEmpty() ? 1.0 : Math.max(0.05, sizes / walls.size()));
    }

    /**
     * The polygons of the solid cells that touch an open one, in cell order. Two cells touch when
     * they share a vertex, compared exactly: a tessellation computes every shared vertex once, so
     * neighbours hold equal positions and their walls meet with no gap.
     */
    private List<List<Position>> rim() {
        Set<Position> vertices = new HashSet<>();
        open.stream().forEach(cell -> vertices.addAll(cellGraph.polygon(cell)));
        List<List<Position>> rim = new ArrayList<>();
        for (int cell = 0; cell < cellGraph.size(); cell++) {
            List<Position> polygon = cellGraph.polygon(cell);
            if (!open.get(cell) && polygon.stream().anyMatch(vertices::contains)) {
                rim.add(polygon);
            }
        }
        return rim;
    }

    /**
     * Per cell, the distance from its centroid to the nearest wall cell; infinite for rock and when there is no wall.
     */
    double[] clearance() {
        return clearance(wallGrid());
    }

    /** {@link #clearance()} against these walls, as {@link #wallGrid} gives them. */
    double[] clearance(PolygonGrid walls) {
        double[] clearance = new double[cellGraph.size()];
        Arrays.fill(clearance, Double.POSITIVE_INFINITY);
        open.stream().forEach(cell -> clearance[cell] = walls.distanceTo(cellGraph.centroid(cell)));
        return clearance;
    }

    /**
     * {@link #clearance(PolygonGrid)} from what it was when only {@code before} were open, all of which still are: a
     * cell's grows only when the wall nearest to it is opened, so it is kept where no cell opened since is that near.
     */
    double[] clearance(PolygonGrid walls, BitSet before, double[] was) {
        BitSet opened = (BitSet) open.clone();
        opened.andNot(before);
        List<ConvexOutline> dug = opened.stream().mapToObj(cell -> new ConvexOutline(cellGraph.polygon(cell))).toList();
        double[] clearance = new double[cellGraph.size()];
        Arrays.fill(clearance, Double.POSITIVE_INFINITY);
        open.stream().forEach(cell -> {
            Position centroid = cellGraph.centroid(cell);
            boolean kept = before.get(cell)
                    && dug.stream().noneMatch(other -> other.distance(centroid) <= was[cell] + ROUNDING);
            clearance[cell] = kept ? was[cell] : walls.distanceTo(centroid);
        });
        return clearance;
    }

    /** The open cells reachable from {@code start} through open neighbours. */
    BitSet reachable(int start) {
        BitSet seen = new BitSet(cellGraph.size());
        Deque<Integer> queue = new ArrayDeque<>();
        seen.set(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            for (int n : cellGraph.neighbours(queue.poll())) {
                if (open.get(n) && !seen.get(n)) {
                    seen.set(n);
                    queue.add(n);
                }
            }
        }
        return seen;
    }

    /** The most open cells that are joined edge to edge (the first such part, on a tie); none if none is open. */
    BitSet biggestPart() {
        BitSet biggest = new BitSet();
        BitSet left = (BitSet) open.clone();
        while (!left.isEmpty()) {
            BitSet part = reachable(left.nextSetBit(0));
            left.andNot(part);
            if (part.cardinality() > biggest.cardinality()) {
                biggest = part;
            }
        }
        return biggest;
    }

    /** How many open cells away from {@code start} each cell is; -1 when it can't be reached. */
    int[] steps(int start) {
        int[] steps = new int[cellGraph.size()];
        Arrays.fill(steps, -1);
        Deque<Integer> queue = new ArrayDeque<>();
        steps[start] = 0;
        queue.add(start);
        while (!queue.isEmpty()) {
            int cell = queue.poll();
            for (int n : cellGraph.neighbours(cell)) {
                if (open.get(n) && steps[n] < 0) {
                    steps[n] = steps[cell] + 1;
                    queue.add(n);
                }
            }
        }
        return steps;
    }

    /**
     * Makes every open cell reachable from {@code start} (#234, "Connectivity"): a breadth-first
     * search over the open cells, and for each part it can't reach, the shortest passage through
     * rock (never through a border cell) to the part it can, carved open. A part that border cells
     * wall in (as in a narrow arm of an {@link Outline}) is closed instead.
     *
     * @return how many cells were carved
     */
    int connect(int start) {
        int carved = 0;
        BitSet reached = reachable(start);
        while (!allReached(reached)) {
            int opened = carveToNearest(reached);
            if (opened < 0) {
                open.and(reached);
                return carved;
            }
            carved += opened;
            reached = reachable(start);
        }
        return carved;
    }

    private boolean allReached(BitSet reached) {
        BitSet rest = (BitSet) open.clone();
        rest.andNot(reached);
        return rest.isEmpty();
    }

    /** Opens the rock on the shortest way from {@code reached} to an open cell that isn't; -1 if there is none. */
    private int carveToNearest(BitSet reached) {
        BitSet unreached = (BitSet) open.clone();
        unreached.andNot(reached);
        return new Wavefront(cellGraph, reached).shortestWayTo(unreached).map(way -> {
            way.forEach(open::set);
            return way.size() - 2;
        }).orElse(-1);
    }

    /** The candidate most open cells away from {@code start}, the first of them on a tie; empty without candidates. */
    OptionalInt farthestFrom(int start, IntStream candidates) {
        int[] steps = steps(start);
        return candidates.reduce((best, cell) -> steps[cell] > steps[best] ? cell : best);
    }

    /**
     * One round of a cellular automaton: a cell is open when more than half of itself and its neighbours are here;
     * border cells never are.
     */
    BitSet smoothed() {
        BitSet next = new BitSet(cellGraph.size());
        for (int cell = 0; cell < cellGraph.size(); cell++) {
            if (cellGraph.onBorder(cell)) {
                continue;
            }
            List<Integer> neighbours = cellGraph.neighbours(cell);
            long count = neighbours.stream().filter(open::get).count() + (open.get(cell) ? 1 : 0);
            if (2 * count > neighbours.size() + 1) {
                next.set(cell);
            }
        }
        return next;
    }

    /**
     * Joins the regions of the open cells that are at least {@code need} from every wall
     * ({@link Passages}).
     *
     * @return the biggest region
     * @throws IllegalStateException if no cell has room
     */
    BitSet widen(double need) {
        return Passages.joiningAll(cellGraph, open).join(need);
    }

    /**
     * As {@link #widen(double)}, but only the regions holding a cell of {@code anchors} are joined;
     * the others are left as they are, open, out of the disc's
     * reach. A maze's nooks (#422) are such regions: joining each would open the walls round it.
     * A region that can't be joined is left apart too, not filled in: in a maze,
     * filling a chamber would cut off every chamber beyond it.
     *
     * @return the biggest region holding an anchor
     */
    BitSet widen(double need, BitSet anchors) {
        return Passages.joiningAnchors(cellGraph, open, anchors).join(need);
    }

    /**
     * The cells, open as here, in a mesh: ids from the chance's source (undrawn, after every
     * choice), so a seed makes the same ids.
     */
    List<Cell> cells(Chance chance) {
        List<CellMesh.Piece> pieces = new ArrayList<>(cellGraph.size());
        for (int cell = 0; cell < cellGraph.size(); cell++) {
            pieces.add(new CellMesh.Piece(cellGraph.polygon(cell), open.get(cell)));
        }
        return CellMesh.generate(pieces, chance::newCellId).cells();
    }
}
