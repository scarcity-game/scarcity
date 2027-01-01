package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.gen.Tessellation;
import java.util.List;

/**
 * A way an area is made (#386): a tessellation, drawn after the openness ({@code tessellation}), and, from its
 * openness draw, a generator; named by the tessellation's type ({@code name}), or with the generator's after it
 * when the tessellation has another way ({@code squares-maze}, {@code voronoi-drunkards-walk}). The area's log
 * describes both as {@code {type, params}}, from them.
 */
record Strategy(String name, TessellationOf tessellation, Openness openness, double weight) {

    /** With the others' sum of 13, an altar's way is 1 in 10 areas of a branch that has altars and fortresses. */
    private static final double ALTAR_WEIGHT = 5.0 / 3;
    /**
     * More than 1 in 10: a fortress has no room on a floor with big mobs, as deep floors often are, so some of the
     * areas drawn this way are plain ones.
     */
    private static final double FORTRESS_WEIGHT = 2.0;

    /**
     * How likely each number of Lloyd relaxation rounds is for a Voronoi area (#424), indexed by the
     * rounds, 0 to 5: none leaves the raw Voronoi of uniform sites, chaotic, with many thin cells; more
     * rounds make the cells rounder and more even, near hexagonal. The most likely is 3, the rounds of
     * the areas that played well ({@link Tessellation.Voronoi#DEFAULT}).
     */
    static final List<Double> RELAXATION_WEIGHTS = List.of(1.0, 1.0, 2.0, 3.0, 2.0, 1.0);

    /** A Voronoi tessellation of drawn rounds, a categorical by {@link #RELAXATION_WEIGHTS}. */
    static final TessellationOf DRAWN_VORONOI =
            chance -> new Tessellation.Voronoi(chance.categorical(RELAXATION_WEIGHTS));

    /** Caves on Voronoi, the way the most areas are made. */
    static final Strategy VORONOI =
            new Strategy(Tessellation.Voronoi.DEFAULT.type(), DRAWN_VORONOI, Openness.CAVES, 4.0);

    /** Caves on Penrose rhombs. */
    static final Strategy PENROSE = fixed(Tessellation.Penrose.DEFAULT, Openness.CAVES, 1.0);

    /**
     * Voronoi caves with an altar on an open patch of hexagons (docs/areas.md, "Altars"). An area with no room for one
     * is a {@link #VORONOI} one.
     */
    static final Strategy ALTAR =
            new Strategy(VORONOI.name() + "-altar", DRAWN_VORONOI, Openness.CAVES, ALTAR_WEIGHT);

    /**
     * Penrose caves round a fortress (docs/areas.md, "Fortresses"). An area with no room for one is a
     * {@link #PENROSE} one.
     */
    static final Strategy FORTRESS =
            new Strategy(PENROSE.name() + "-fortress", PENROSE.tessellation(), Openness.CAVES, FORTRESS_WEIGHT);

    /** An area's tessellation, with any of its parameters that are drawn per area drawn from {@code chance}. */
    @FunctionalInterface
    interface TessellationOf {
        Tessellation of(Chance chance);
    }

    /** A way whose tessellation draws nothing. */
    static Strategy fixed(Tessellation tessellation, Openness openness, double weight) {
        return new Strategy(tessellation.type(), _ -> tessellation, openness, weight);
    }

    /** A maze on a tessellation that draws nothing (#422), named {@code <tessellation>-maze}. */
    static Strategy maze(Tessellation tessellation, double weight) {
        return new Strategy(tessellation.type() + "-maze", _ -> tessellation, Openness.MAZE, weight);
    }
}
