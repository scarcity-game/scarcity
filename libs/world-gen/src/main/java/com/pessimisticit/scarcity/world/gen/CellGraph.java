package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.ConvexOutline;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * A tessellation as a graph of cells (#234): what every generator works on, so any generator
 * can run on any tessellation. Cells are numbered {@code 0} to {@code size() - 1}; each is a
 * convex, counter-clockwise polygon in area coordinates. Neighbours share an edge. A cell on
 * the border has an edge it shares with no cell; generators keep border cells solid, so the
 * walls always enclose the open ones.
 */
public interface CellGraph {

    int size();

    /** The cell's polygon: convex, counter-clockwise, in metres. */
    List<Position> polygon(int cell);

    Position centroid(int cell);

    /** The cells that share an edge with {@code cell}, in a fixed order. */
    List<Integer> neighbours(int cell);

    /** The other cells that share a vertex with {@code cell}, border cells too, in order. */
    List<Integer> touching(int cell);

    /** True if the cell has an edge it shares with no other cell. */
    boolean onBorder(int cell);

    /** The shortest edge any cell has, in metres: the narrowest gap a one-cell passage leaves. */
    double minEdge();

    /** The lower-left and upper-right corners of the box around every cell. */
    List<Position> bounds();

    /**
     * The walls round the cells in {@code open}: one {@code wall} entity per solid cell
     * that touches an open cell (shares an edge or a vertex with it), its polygon the cell's own
     * (docs/areas.md, "Walls"). They leave no gap between the open cells and the outside.
     * Rock deeper in has no wall: nothing reaches it, and a wall's size and shape mustn't tell a
     * player how far the rock goes. They have no material and no mass yet: the level gives them
     * its material ({@code Layout.cellWalls(material)}).
     */
    default List<Entity> walls(BitSet open) {
        return new OpenCells(this, open).walls();
    }

    /**
     * The mean cell's side: the square root of the mean cell area, the {@code side} a {@link Tessellation} was asked
     * for.
     */
    default double meanSide() {
        double area = IntStream.range(0, size()).mapToDouble(cell -> new ConvexOutline(polygon(cell)).area()).sum();
        return Math.sqrt(area / size());
    }

    /** Whether every cell is at least {@code width} wide ({@link ConvexOutline#width}). */
    default boolean atLeastAsWideAs(double width) {
        for (int c = 0; c < size(); c++) {
            if (new ConvexOutline(polygon(c)).width() < width) {
                return false;
            }
        }
        return true;
    }

    /**
     * The cells whose centroid is inside {@code shape}: the most of them that are joined edge to edge.
     *
     * @throws IllegalArgumentException if no cell's centroid is inside it
     */
    default CellGraph within(List<Position> shape) {
        BitSet inside = new BitSet(size());
        for (int c = 0; c < size(); c++) {
            if (Outline.contains(shape, centroid(c))) {
                inside.set(c);
            }
        }
        BitSet biggest = new OpenCells(this, inside).biggestPart();
        if (biggest.isEmpty()) {
            throw new IllegalArgumentException("outline: no cell's centroid is inside it");
        }
        return PolygonGraph.part(biggest.stream().mapToObj(this::polygon).toList());
    }

    /** The ids of the cells on the graph's edge, in the order of {@code cells}. */
    default List<String> outer(List<Cell> cells) {
        Set<List<Position>> edge = new HashSet<>();
        for (int c = 0; c < size(); c++) {
            if (onBorder(c)) {
                edge.add(polygon(c));
            }
        }
        return cells.stream().filter(cell -> edge.contains(cell.polygon())).map(Cell::id).toList();
    }
}
