package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.SplittableRandom;

/**
 * Maze levels on one tiling (#422), held to what every cave level is (a disc can go between the
 * stairs, the walls leave no gap, the stairs are clear of them): the tessellation is the
 * subclass's, {@link SquaresMazeTest} and {@link RhombilleMazeTest} the two the dive game plays.
 */
abstract class MazeLevelContract extends CaveLevelContract {

    private final Tessellation tessellation;

    MazeLevelContract(Tessellation tessellation) {
        this.tessellation = tessellation;
    }

    @Override
    CellGraph graph(Chance chance) {
        return tessellation.make(W, H, WorldGen.cellSize(DIVER), chance);
    }

    @Override
    Generator generator() {
        return new MazeGenerator(MazeGenerator.Settings.DEFAULT);
    }

    @Override
    Layout layout(long seed) {
        return WorldGen.make(W, H, DIVER, tessellation, generator(), new SplittableRandom(seed));
    }

    /**
     * The stairs are far apart along the maze: more than 5 m of cells (each at least {@code cellSize} across)
     * through open cells. As the crow flies they can be close, on either side of a wall (one rhombille seed
     * puts them 3.9 m apart and 65 cells along the way).
     */
    @Override
    void assertStairsApart(Layout layout, long seed) {
        Made made = made(seed);
        int[] steps = WorldGen.steps(made.graph(), made.cave().open(), made.cave().up());
        assertThat(steps[made.cave().down()] * WorldGen.cellSize(DIVER)).isGreaterThan(5.0);
    }
}
