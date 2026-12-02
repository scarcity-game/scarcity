package com.pessimisticit.scarcity.world.gen;

/** {@link Tessellation.Squares} with a maze (#422). */
class SquaresMazeTest extends MazeLevelContract {

    SquaresMazeTest() {
        super(new Tessellation.Squares());
    }

    @Override
    String firstDraw() {
        return "maze.start";
    }
}
