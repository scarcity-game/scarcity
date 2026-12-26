package com.pessimisticit.scarcity.world.gen;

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
        return new WorldGen(tessellation, generator()).make(Frames.box(W, H, DIVER), DIVER, new SplittableRandom(seed));
    }

    /**
     * The stairs are far apart along the maze: more than 5 m of cells (each at least {@code cellSize} across)
     * through open cells. As the crow flies they can be close, on either side of a wall (one rhombille seed
     * puts them 3.9 m apart and 65 cells along the way).
     */
    @Override
    boolean tunnelled() {
        return true;
    }
}
