package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.ConvexOutline;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Segment;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** {@link Tessellation.Rhombitrihexagonal} with caves, held to what every cave area is (#1753). */
class WorldGenRhombitrihexagonalTest extends LatticeCaveContract {

    private static final double EDGE = Tessellation.Rhombitrihexagonal.EDGE * WorldGen.cellSize(MOVER);
    private static final double ROUNDING = 1e-9;

    WorldGenRhombitrihexagonalTest() {
        super(new Tessellation.Rhombitrihexagonal());
    }

    /** The open floor is whole cells, no clipped sliver: regular triangles, squares and hexagons of one edge. */
    @ParameterizedTest
    @MethodSource("seeds")
    void everyFloorCellIsAWholeRegularCell(long seed) {
        for (List<Position> cell : layout(seed).openCells()) {
            assertThat(cell.size()).as("%s", cell).isIn(3, 4, 6);
            assertThat(new ConvexOutline(cell).edges()).extracting(Segment::length)
                    .allSatisfy(length -> assertThat(length).isCloseTo(EDGE, within(ROUNDING)));
            double corner = Math.PI / cell.size();
            assertThat(new ConvexOutline(cell).area()).as("regular %s", cell)
                    .isCloseTo(cell.size() * EDGE * EDGE / (4 * Math.tan(corner)), within(ROUNDING));
        }
    }

    /** Round every vertex away from the box's sides are a triangle, two squares and a hexagon. */
    @ParameterizedTest
    @MethodSource("seeds")
    void everyInnerVertexHasATriangleTwoSquaresAndAHexagon(long seed) {
        CellGraph graph = made(seed).graph();
        Map<Position, List<Integer>> corners = new HashMap<>();
        for (int cell = 0; cell < graph.size(); cell++) {
            for (Position vertex : graph.polygon(cell)) {
                corners.computeIfAbsent(vertex, _ -> new ArrayList<>()).add(graph.polygon(cell).size());
            }
        }
        double clear = 3 * EDGE;
        corners.forEach((vertex, sizes) -> {
            if (vertex.x() > clear && vertex.x() < W - clear && vertex.y() > clear && vertex.y() < H - clear) {
                assertThat(sizes).as("%s", vertex).containsExactlyInAnyOrder(3, 4, 4, 6);
            }
        });
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void neighboursAreSymmetricAcrossEveryEdge(long seed) {
        Map<String, Cell> cells = new HashMap<>();
        layout(seed).cells().forEach(cell -> cells.put(cell.id(), cell));
        for (Cell cell : cells.values()) {
            assertThat(cell.neighbours()).filteredOn(next -> next.cell() != null).allSatisfy(next ->
                    assertThat(cells.get(next.cell()).neighbours())
                            .filteredOn(back -> cell.id().equals(back.cell()))
                            .singleElement()
                            .satisfies(back -> assertThat(back.width()).isEqualTo(next.width())));
        }
    }
}
