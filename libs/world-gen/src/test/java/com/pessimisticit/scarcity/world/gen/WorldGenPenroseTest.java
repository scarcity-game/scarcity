package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/**
 * {@link Tessellation.Penrose}: an aperiodic Penrose rhomb tiling with caves in it, held to what every cave level is.
 */
class WorldGenPenroseTest extends CaveLevelContract {

    @Override
    CellGraph graph(Chance chance) {
        return new PenroseGraph(W, H, Tessellation.Penrose.DEFAULT.edge() * WorldGen.cellSize(DIVER), chance);
    }

    @Override
    Generator generator() {
        return new CaveGenerator(CaveGenerator.Settings.DEFAULT);
    }

    @Override
    Layout layout(long seed) {
        return new WorldGen(Tessellation.Penrose.DEFAULT, generator()).make(Frames.box(W, H, DIVER), DIVER,
                new SplittableRandom(seed));
    }

    @Test
    void aWayPinchedByThinRhombsIsFilledInRatherThanWidenedForever() {
        // Seed 185: widening one region's way opened a cell that was a region of its own with no
        // way out; filling that in undid the widening, and the passages went round for 752 rounds.
        assertThat(layout(185).cells()).isNotEmpty();
    }
}
