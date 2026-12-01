package com.pessimisticit.scarcity.world.gen;

/** {@link Tessellation.Rhombille} with a maze (#422). */
class RhombilleMazeTest extends MazeLevelContract {

    RhombilleMazeTest() {
        super(new Tessellation.Rhombille());
    }

    /** As for rhombille caves: its border has more, smaller cells (258 to 289 walls over the 40 seeds). */
    @Override
    int maxWalls() {
        return 320;
    }

    @Override
    String firstDraw() {
        return "rhombille.origin.x";
    }
}
