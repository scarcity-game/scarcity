package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;

/**
 * A Penrose rhomb tiling (P3) of the box [0, width] by [0, height], aperiodic: made by de Bruijn's
 * pentagrid method. Five families of parallel lines, family {@code j} at right angles to the unit
 * vector {@code e_j} at {@code rotation + 72° j} and offset by {@code γ_j}, cross; each crossing of
 * two lines is one rhomb, thick (72°) or thin (36°), each side {@code edge} metres. The offsets
 * {@code γ_0..γ_3} and the rotation are drawn ({@code penrose.offset[j]},
 * {@code penrose.rotation}); {@code γ_4} is minus their sum, so the tiling is a true Penrose one.
 *
 * <p>Every vertex is {@code Σ K_j e_j} for five integers {@code K}: its key. A vertex's position
 * is computed once per key, so rhombs that meet hold equal {@link Position}s and the tiling is
 * edge to edge with no T-junction. Rhombs that cross the box are clipped to it; where a shared
 * edge crosses a side, both cells compute the crossing from the edge's ends in the same order, and
 * a point on a side has that side's coordinate exactly. Pieces that collapse to nothing are left
 * out. The rhombs are made by {@link PenroseTiling}; the cells are a {@link PolygonGraph}.
 */
public final class PenroseGraph extends PolygonGraph {

    private final double edge;

    public PenroseGraph(double width, double height, double edge, Recorder recorder) {
        this(new PenroseTiling(width, height, edge, recorder));
    }

    private PenroseGraph(PenroseTiling tiling) {
        super(tiling.rhombs(), new Position(0.0, 0.0), new Position(tiling.width(), tiling.height()));
        this.edge = tiling.edge();
    }

    /** The side of every rhomb, in metres. */
    public double edge() {
        return edge;
    }
}
