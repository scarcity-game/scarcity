package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Makes a {@link Layout} (#234, #310): a tessellation, a generator over its cells, then the
 * walls, the stairs and the spawn points. The same random source and arguments give the same
 * layout.
 */
public final class WorldGen {

    /** The smallest cell side, in metres. */
    public static final double MIN_CELL = 0.8;

    /** The part of a one-cell passage the largest passer's diameter may fill. */
    public static final double FILL = 0.75;

    private final Tessellation tessellation;
    private final Generator generator;

    /** Levels of any tessellation with any generator (#386). */
    public WorldGen(Tessellation tessellation, Generator generator) {
        this.tessellation = tessellation;
        this.generator = generator;
    }

    /** The cell side for a tessellation the largest entity, of radius {@code passerRadius}, must pass through. */
    public static double cellSize(double passerRadius) {
        return Math.max(MIN_CELL, 2 * passerRadius / FILL);
    }

    /**
     * The room a passer keeps from every wall beyond its own radius, in metres: a disc of radius
     * {@code passerRadius + MARGIN} fits.
     */
    public static final double MARGIN = 0.1;

    /** The box, the cell side and the outline of a level (#395, #387). */
    public record Frame(double width, double height, double side, Outline outline) {
    }

    /**
     * A level over the {@code frame}'s box from (0, 0): its outline is drawn first, then the
     * tessellation over the whole box, with cells of mean area {@code side²}, of which only the
     * cells whose centroid is inside the outline are kept, and of those the most that are joined
     * edge to edge ({@link CellGraph#within}); then the generator's plan for a disc of radius
     * {@code passerRadius + MARGIN}, then its walls, cells, stairs and spawns. The outline's edge
     * cells are the layout's {@link Layout#outer()}.
     *
     * @throws IllegalArgumentException if the side is below {@code cellSize(passerRadius)}: the
     *         passer must still fit a one-cell passage (#395)
     */
    public Layout make(Frame frame, double passerRadius, RandomGenerator rng) {
        double width = frame.width();
        double height = frame.height();
        double side = frame.side();
        if (side < cellSize(passerRadius)) {
            throw new IllegalArgumentException("cell side " + side + " m is below " + cellSize(passerRadius)
                    + " m, the least a passer of radius " + passerRadius + " m fits through");
        }
        Chance chance = new Chance(rng);
        List<Position> shape = frame.outline().draw(width, height, chance);
        CellGraph whole = tessellation.make(width, height, side, chance);
        CellGraph graph = shape == null ? whole : whole.within(shape);
        Plan plan = generator.generate(graph, chance, passerRadius + MARGIN);
        return plan.layout(graph, chance);
    }
}
