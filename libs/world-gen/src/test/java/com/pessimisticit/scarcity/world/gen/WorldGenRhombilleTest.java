package com.pessimisticit.scarcity.world.gen;

/** {@link Tessellation.Rhombille} with caves, held to what every cave level is (#420). */
class WorldGenRhombilleTest extends LatticeCaveContract {

    WorldGenRhombilleTest() {
        super(new Tessellation.Rhombille());
    }

    @Override
    int maxWalls() {
        return 320;
    }

    @Override
    String firstDraw() {
        return "rhombille.origin.x";
    }
}
