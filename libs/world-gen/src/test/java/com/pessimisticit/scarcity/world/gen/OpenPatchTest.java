package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.BitSet;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** Caves with a {@link Patch} kept open (#1699), on hexagons inlaid in Voronoi cells. */
class OpenPatchTest {

    private static final double MOVER = 0.3;
    private static final double NEED = MOVER + WorldGen.MARGIN;
    private static final double W = 24.0;
    private static final double H = 18.0;

    private static Patch patch(long seed) {
        SplittableRandom random = new SplittableRandom(1000 + seed);
        Position middle = new Position(random.nextDouble(10.0, 14.0), random.nextDouble(8.0, 10.0));
        double radius = random.nextDouble(3.0, 5.0);
        return Patch.regular(middle, radius, 3 + (int) (seed % 10), random.nextDouble(2 * Math.PI));
    }

    private static Tessellation inlaid(Patch patch) {
        return new Tessellation.Inlaid(Tessellation.Voronoi.DEFAULT, new Tessellation.Hexagons(), patch);
    }

    private static Generator caves(Patch patch) {
        return new CaveGenerator(CaveGenerator.Settings.DEFAULT, patch);
    }

    @Test
    void thePatchIsOpenFloorAndThePasserGetsThereFromTheStairs() {
        for (long seed = 0; seed < 300; seed++) {
            Patch patch = patch(seed);
            Chance chance = new Chance(new SplittableRandom(seed));
            CellGraph graph = inlaid(patch).make(W, H, WorldGen.cellSize(MOVER), chance);
            Plan plan = caves(patch).generate(graph, chance, NEED);
            BitSet open = plan.open();
            BitSet region = new Navigation(graph, open, NEED).region(plan.up());
            boolean reached = false;
            for (int cell = 0; cell < graph.size(); cell++) {
                if (patch.covers(graph.centroid(cell))) {
                    assertThat(open.get(cell)).as("seed %d: cell %d of the patch", seed, cell).isTrue();
                    reached |= region.get(cell);
                }
            }
            assertThat(reached).as("seed %d: the passer gets into the patch", seed).isTrue();
        }
    }

    @Test
    void noStairsAndNoSpawnsAreInThePatch() {
        for (long seed = 0; seed < 200; seed++) {
            Patch patch = patch(seed);
            Layout layout = new WorldGen(inlaid(patch), caves(patch)).make(Frames.box(W, H, MOVER),
                    new WorldGen.StairCount(4, 4, 4), MOVER, new SplittableRandom(seed));
            assertThat(layout.stairs()).as("seed %d", seed).noneMatch(patch::covers);
            assertThat(layout.spawns()).as("seed %d", seed).isNotEmpty().noneMatch(patch::covers);
            assertThat(layout.cells().stream().filter(cell -> patch.covers(cell.position())))
                    .as("seed %d", seed).isNotEmpty().allMatch(cell -> cell.kind() == Cell.Kind.FLOOR);
        }
    }

    /** An outline trims the inlaid tiling; a small patch in the middle stays clear of its edge. */
    @Test
    void thePatchIsOpenInsideAnOutline() {
        Patch patch = Patch.regular(new Position(W / 2, H / 2), 3.0, 6, 0.2);
        WorldGen.Frame frame = new WorldGen.Frame(W, H, WorldGen.cellSize(MOVER), Outline.Star.DEFAULT);
        for (long seed = 0; seed < 100; seed++) {
            Layout layout = new WorldGen(inlaid(patch), caves(patch)).make(frame, MOVER, new SplittableRandom(seed));
            assertThat(layout.cells().stream().filter(cell -> patch.covers(cell.position())))
                    .as("seed %d", seed).isNotEmpty().allMatch(cell -> cell.kind() == Cell.Kind.FLOOR);
            assertThat(layout.stairs()).as("seed %d", seed).noneMatch(patch::covers);
        }
    }

    @Test
    void aPatchThatReachesTheAreasOutlineIsRefused() {
        Patch patch = new Patch(List.of(new Position(0.1, 0.1), new Position(W - 0.1, 0.1),
                new Position(W - 0.1, H - 0.1), new Position(0.1, H - 0.1)));
        WorldGen worldGen = new WorldGen(Tessellation.Voronoi.DEFAULT, caves(patch));
        assertThatThrownBy(() -> worldGen.make(Frames.box(W, H, MOVER), MOVER, new SplittableRandom(0)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("patch");
    }
}
