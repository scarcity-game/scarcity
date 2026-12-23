package com.pessimisticit.scarcity.world.engine;

import static com.pessimisticit.scarcity.world.engine.Room.ORBITER;
import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.mesh.CellMesh;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** {@code dig} and {@code fill} through the engine: cell writes, wall entities, the log. */
class CellEditTest {

    private final Random rng = new Random(11);
    /** One for every advance, as in world: a new one each time would make the same ids again. */
    private final ScriptedRandom advanceRng = new ScriptedRandom();
    private final List<Cell> strip = strip();
    private final Store store = store();

    private List<Cell> strip() {
        List<CellMesh.Piece> pieces = new ArrayList<>();
        for (int col = 0; col < 4; col++) {
            pieces.add(new CellMesh.Piece(List.of(new Position(col, 0), new Position(col + 1.0, 0),
                    new Position(col + 1.0, 1), new Position(col, 1)), col == 0));
        }
        return CellMesh.generate(pieces, () -> Ids.newId(ResourceKind.CELL, rng)).cells();
    }

    private Store store() {
        Entity digger = Room.orbiter().withActions(List.of("step", "wait", "dig", "fill"));
        Store store = new Store(Room.area(10.0)).putCells(strip).put(ORBITER, digger);
        strip.stream().filter(cell -> cell.kind() == Cell.Kind.WALL).forEach(cell ->
                store.put(Ids.newId(ResourceKind.ENTITY, rng), Materials.get("granite").wall(cell)));
        return store;
    }

    private String at(int col) {
        return strip.stream().filter(cell -> cell.position().x() == col + 0.5).findFirst().orElseThrow().id();
    }

    private AdvanceResult run(String type, String cell) {
        return store.advance(Room.intent(new ActionSpec(type, Room.object("{\"cell\":\"" + cell + "\"}"))),
                advanceRng);
    }

    @Test
    void digWritesTheChangedCellsAtTheNextVersionAndLogsThemWithTheirStates() {
        AdvanceResult result = run("dig", at(1));
        assertThat(store.cell(at(1)).kind()).isEqualTo(Cell.Kind.FLOOR);
        assertThat(store.cell(at(2)).kind()).isEqualTo(Cell.Kind.WALL);
        assertThat(result.writes().stream().filter(Write::cell).map(Write::id)).contains(at(1), at(2));
        assertThat(result.writes().stream().filter(Write::cell).map(write -> write.version())).containsOnly(2L);
        assertThat(result.created()).hasSize(1);
        assertThat(result.destroyed()).hasSize(1);
        List<LogChange> cellChanges = result.log().stream().flatMap(logEntry -> logEntry.changes().stream())
                .filter(change -> change.type().equals("cell")).toList();
        assertThat(cellChanges).extracting(LogChange::id).contains(at(1), at(2));
        assertThat(cellChanges).allSatisfy(change -> {
            assertThat(change.op()).isEqualTo(LogChange.Op.CHANGED);
            assertThat(change.version()).isEqualTo(2L);
        });
    }

    @Test
    void fillAfterDigRestoresTheKindsAndCountsVersionsUp() {
        run("dig", at(1));
        AdvanceResult result = run("fill", at(1));
        assertThat(store.cell(at(1)).kind()).isEqualTo(Cell.Kind.WALL);
        assertThat(store.cell(at(2)).kind()).isEqualTo(Cell.Kind.ROCK);
        assertThat(result.writes().stream().filter(Write::cell).map(write -> write.version())).containsOnly(3L);
    }
}
