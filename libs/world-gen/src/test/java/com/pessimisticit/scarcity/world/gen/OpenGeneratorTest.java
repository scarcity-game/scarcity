package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Cell;
import java.util.BitSet;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** {@link OpenGenerator}: one room filling its outline, walled by the border's ring of cells. */
class OpenGeneratorTest {

    private static final double PASSER = 0.45;
    private static final double SIDE = 30.0;

    @Test
    void everyCellButTheBordersIsOpenAndNothingIsDrawn() {
        SplittableRandom rng = new SplittableRandom(3);
        Chance chance = new Chance(rng);
        CellGraph graph = new Tessellation.Hexagons().make(SIDE, SIDE, WorldGen.cellSize(PASSER), chance);
        SplittableRandom untouched = new SplittableRandom(3);
        new Tessellation.Hexagons().make(SIDE, SIDE, WorldGen.cellSize(PASSER), new Chance(untouched));
        Plan plan = new OpenGenerator().generate(graph, chance, PASSER + WorldGen.MARGIN);
        BitSet open = plan.open();

        for (int c = 0; c < graph.size(); c++) {
            assertThat(open.get(c)).as("cell %d", c).isEqualTo(!graph.onBorder(c));
        }
        assertThat(rng.nextLong()).isEqualTo(untouched.nextLong());
        assertThat(plan.spawns()).isNotEmpty().allMatch(open::get);
    }

    @Test
    void aTwelveSidedHexRoomIsFloorInsideItsOuterRing() {
        Layout layout = new WorldGen(new Tessellation.Hexagons(), new OpenGenerator()).make(
                new WorldGen.Frame(SIDE, SIDE, WorldGen.cellSize(PASSER), new Outline.Polygon(12, 12)), PASSER,
                new SplittableRandom(7));

        assertThat(layout.cells()).filteredOn(cell -> !layout.outer().contains(cell.id()))
                .isNotEmpty().allMatch(cell -> cell.kind() == Cell.Kind.FLOOR);
        assertThat(layout.cells()).filteredOn(cell -> cell.kind() == Cell.Kind.WALL).extracting(Cell::id)
                .isNotEmpty().allMatch(layout.outer()::contains);
    }
}
