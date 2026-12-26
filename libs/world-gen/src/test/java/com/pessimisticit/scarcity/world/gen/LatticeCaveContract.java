package com.pessimisticit.scarcity.world.gen;

import java.util.SplittableRandom;

/**
 * Cave levels on one {@link HexLattice} tiling, held to what every cave level is: the
 * tessellation is the subclass's, and {@link WorldGenHexagonsTest} and {@link WorldGenRhombilleTest}
 * are the two of them.
 */
abstract class LatticeCaveContract extends CaveLevelContract {

    private final Tessellation tessellation;

    LatticeCaveContract(Tessellation tessellation) {
        this.tessellation = tessellation;
    }

    @Override
    CellGraph graph(Chance chance) {
        return tessellation.make(W, H, WorldGen.cellSize(DIVER), chance);
    }

    @Override
    Generator generator() {
        return new CaveGenerator(CaveGenerator.Settings.DEFAULT);
    }

    @Override
    Layout layout(long seed) {
        return new WorldGen(tessellation, new CaveGenerator(CaveGenerator.Settings.DEFAULT))
                .make(Frames.box(W, H, DIVER), DIVER, new SplittableRandom(seed));
    }
}
