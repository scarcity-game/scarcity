package com.pessimisticit.scarcity.world.gen;

import java.util.SplittableRandom;

/** {@link Tessellation.Voronoi} with a drunkard's walk (#423), held to what every cave level is. */
class WorldGenDrunkardsWalkTest extends CaveLevelContract {

    @Override
    CellGraph graph(Chance chance) {
        return Tessellation.Voronoi.DEFAULT.make(W, H, WorldGen.cellSize(DIVER), chance);
    }

    @Override
    Generator generator() {
        return new DrunkardsWalkGenerator(DrunkardsWalkGenerator.Settings.DEFAULT);
    }

    @Override
    Layout layout(long seed) {
        return new WorldGen(Tessellation.Voronoi.DEFAULT, generator()).make(Frames.box(W, H, DIVER), DIVER,
                new SplittableRandom(seed));
    }

    /** Tunnels: as the crow flies the stairs can be close, on either side of a wall. */
    @Override
    boolean tunnelled() {
        return true;
    }
}
