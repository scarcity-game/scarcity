package com.pessimisticit.scarcity.world.model;

import com.pessimisticit.scarcity.world.model.mesh.CellMesh;
import java.util.List;
import java.util.Random;

/** Cells for tests, made by {@link CellMesh} so they are a real tiling. */
final class TestCells {

    private TestCells() {
    }

    /** Two 1 m squares side by side: floor at x 0..1, wall at x 1..2. */
    static Cell wallCell() {
        Random rng = new Random(1);
        CellMesh mesh = CellMesh.generate(List.of(
                new CellMesh.Piece(List.of(
                        new Position(0, 0), new Position(1, 0), new Position(1, 1), new Position(0, 1)), true),
                new CellMesh.Piece(List.of(
                        new Position(1, 0), new Position(2, 0), new Position(2, 1), new Position(1, 1)), false)),
                () -> ResourceKind.CELL.newId(rng));
        return mesh.cells().stream().filter(cell -> cell.kind() == Cell.Kind.WALL)
                .findFirst().orElseThrow().withVersion(1);
    }
}
