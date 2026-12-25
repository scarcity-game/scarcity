package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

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
        return WorldGen.make(W, H, DIVER, Tessellation.Voronoi.DEFAULT, generator(), new SplittableRandom(seed));
    }

    /** Apart along the tunnels, as in a maze: as the crow flies they can be close, on either side of a wall. */
    @Override
    void assertStairsApart(Layout layout, long seed) {
        Made made = made(seed);
        int[] steps = WorldGen.steps(made.graph(), made.cave().open(), made.cave().up());
        assertThat(steps[made.cave().down()] * WorldGen.cellSize(DIVER)).isGreaterThan(5.0);
    }
}
