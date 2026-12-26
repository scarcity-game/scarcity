package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** {@link Tessellation.Voronoi}: a Voronoi tessellation with caves in it (#312), and what every cave level is. */
class WorldGenVoronoiTest extends CaveLevelContract {

    @Override
    CellGraph graph(Chance chance) {
        return new VoronoiGraph(W, H, Tessellation.Voronoi.sites(W, H, WorldGen.cellSize(DIVER)),
                Tessellation.Voronoi.DEFAULT.relaxations(),
                chance);
    }

    @Override
    Generator generator() {
        return new CaveGenerator(CaveGenerator.Settings.DEFAULT);
    }

    @Override
    Layout layout(long seed) {
        return new WorldGen(Tessellation.Voronoi.DEFAULT, generator()).make(Frames.box(W, H, DIVER), DIVER,
                new SplittableRandom(seed));
    }

    @Test
    void aLevelSixteenTimesTheAreaIsMadeInSeconds() {
        // 96 x 72 m, about 10,800 cells (#371): it once took minutes, and its caves need more than
        // a hundred rounds of joining passages. It takes about 4 s on one core, run alone. The bound
        // is on this thread's CPU time, not the wall clock, so a loaded machine (other tests run in
        // parallel, other builds) does not fail it (#553); making levels uses no other thread.
        ThreadMXBean threads = ManagementFactory.getThreadMXBean();
        long start = threads.getCurrentThreadCpuTime();
        Layout big = new WorldGen(Tessellation.Voronoi.DEFAULT, generator()).make(Frames.box(96.0, 72.0, DIVER), DIVER,
                new SplittableRandom(11));
        assertThat(big.cells()).hasSizeGreaterThan(10_000);
        assertThat((threads.getCurrentThreadCpuTime() - start) / 1e9).as("CPU seconds").isLessThan(30.0);
    }
}
