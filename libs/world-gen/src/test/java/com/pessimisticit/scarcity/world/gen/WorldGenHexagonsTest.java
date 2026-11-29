package com.pessimisticit.scarcity.world.gen;

/** {@link Tessellation.Hexagons} with caves, held to what every cave level is (#419). */
class WorldGenHexagonsTest extends LatticeCaveContract {

    WorldGenHexagonsTest() {
        super(new Tessellation.Hexagons());
    }

    @Override
    String firstDraw() {
        return "hexagons.origin.x";
    }
}
