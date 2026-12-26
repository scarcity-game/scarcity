package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.BitSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class SquareGridTest {

    private final SquareGrid grid = new SquareGrid(3, 3, 1.0);

    @Test
    void cellsAreNumberedRowByRowWithNeighboursEastNorthWestSouth() {
        int centre = grid.cell(1, 1);
        assertThat(centre).isEqualTo(4);
        assertThat(grid.neighbours(centre)).containsExactly(5, 7, 3, 1);
        assertThat(grid.centroid(centre)).isEqualTo(new Position(1.5, 1.5));
        assertThat(grid.polygon(centre)).containsExactly(new Position(1.0, 1.0), new Position(2.0, 1.0),
                new Position(2.0, 2.0), new Position(1.0, 2.0));
        assertThat(grid.onBorder(centre)).isFalse();
        assertThat(grid.onBorder(0)).isTrue();
    }

    @Test
    void everySolidCellTouchingAnOpenOneIsItsOwnWall() {
        BitSet open = new BitSet();
        open.set(grid.cell(1, 1));
        List<Entity> walls = grid.walls(open);
        // The eight cells round the middle, corners included, each a one-cell square, in cell order.
        assertThat(walls).extracting(Entity::polygon).containsExactly(
                rect(0, 0, 1, 1), rect(1, 0, 2, 1), rect(2, 0, 3, 1),
                rect(0, 1, 1, 2), rect(2, 1, 3, 2),
                rect(0, 2, 1, 3), rect(1, 2, 2, 3), rect(2, 2, 3, 3));
    }

    @Test
    void rockThatTouchesNoOpenCellHasNoWall() {
        assertThat(grid.walls(new BitSet())).isEmpty();
        SquareGrid wide = new SquareGrid(5, 3, 1.0);
        BitSet open = new BitSet();
        open.set(wide.cell(1, 1));
        // Columns 3 and 4 touch no open cell.
        assertThat(wide.walls(open)).hasSize(8);
    }

    @Test
    void twoOpenCellsAreJoinedThroughTheRock() {
        SquareGrid wide = new SquareGrid(7, 3, 1.0);
        BitSet open = new BitSet();
        open.set(wide.cell(1, 1));
        open.set(wide.cell(5, 1));
        assertThat(new OpenCells(wide, open).connect(wide.cell(1, 1))).isEqualTo(3);
        assertThat(open.cardinality()).isEqualTo(5);
        assertThat(new OpenCells(wide, open).reachable(wide.cell(1, 1))).isEqualTo(open);
    }

    private static List<Position> rect(double x0, double y0, double x1, double y1) {
        return List.of(new Position(x0, y0), new Position(x1, y0), new Position(x1, y1), new Position(x0, y1));
    }
}
