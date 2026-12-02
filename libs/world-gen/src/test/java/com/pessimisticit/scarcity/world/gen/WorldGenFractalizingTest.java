package com.pessimisticit.scarcity.world.gen;

/** {@link Tessellation.Fractalizing} with caves, held to what every cave level is (#596). */
class WorldGenFractalizingTest extends LatticeCaveContract {

    WorldGenFractalizingTest() {
        super(new Tessellation.Fractalizing());
    }

    @Override
    int maxWalls() {
        return 320;
    }

    @Override
    String firstDraw() {
        return "fractalizing.origin.x";
    }
}
