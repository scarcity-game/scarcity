package com.pessimisticit.scarcity.world.model;

import static com.pessimisticit.scarcity.world.model.TestCells.wallCell;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TurnRequestTest {

    private static final String AREA = "area:00000000-0000-4000-8000-000000000002";
    private static final String MOUSE = "entity:00000000-0000-4000-8000-000000000004";
    private static final String WALL = "entity:00000000-0000-4000-8000-000000000005";

    @Test
    void aRequestReadsBackWithItsEntitiesAndCellsTyped() {
        Cell cell = wallCell();
        Entity mouse = Prototypes.get("mouse").withActions(List.of("step", "wait"))
                .withPosition(new Position(0.5, 0.5)).withId(MOUSE);
        Entity wall = Materials.get("granite").wall(cell).withId(WALL);
        TurnRequest request = new TurnRequest(AREA, MOUSE, 3, 12.0, 8.0, mouse, List.of(wall), List.of(cell), Map.of(), 0.3);

        TurnRequest read = WorldJson.fromJson(WorldJson.toJson(request), TurnRequest.class);

        assertThat(read.self().id()).isEqualTo(MOUSE);
        assertThat(read.self().actions()).containsExactly("step", "wait");
        assertThat(read.entities()).singleElement().satisfies(entity -> assertThat(entity.cell()).isEqualTo(cell.id()));
        assertThat(read.cells()).singleElement().satisfies(readCell -> assertThat(readCell.kind()).isEqualTo(Cell.Kind.WALL));
        assertThat(read.version()).isEqualTo(3);
        assertThat(read.range()).isEqualTo(8.0);
    }

    @Test
    void theGamesFactionsComeWithTheTurnAndAbsentIsNone() {
        Entity mouse = Prototypes.get("mouse").withPosition(new Position(0.5, 0.5)).withId(MOUSE);
        TurnRequest request = new TurnRequest(AREA, MOUSE, 3, 12.0, 8.0, mouse, List.of(), List.of(),
                Factions.standard(), null);
        assertThat(WorldJson.fromJson(WorldJson.toJson(request), TurnRequest.class).factions())
                .isEqualTo(Factions.standard());
        String without = WorldJson.toJson(new TurnRequest(AREA, MOUSE, 3, 12.0, 8.0, mouse, List.of(), List.of(), null, null));
        assertThat(without).doesNotContain("factions");
        assertThat(WorldJson.fromJson(without, TurnRequest.class).factions()).isEmpty();
    }

    @Test
    void selfMustBeTheTurnsEntity() {
        Entity other = Prototypes.get("mouse").withId(WALL);
        assertThatThrownBy(() -> new TurnRequest(AREA, MOUSE, 3, 12.0, 8.0, other, List.of(), List.of(), Map.of(), null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("self");
    }

    @Test
    void anAnswerWithoutReportedLeavesTheKeyOut() {
        ActionSpec wait = new ActionSpec("wait", WorldJson.toObject(Map.of("duration", 1.0)));
        String json = WorldJson.toJson(new TurnAnswer(wait, null));
        assertThat(json).doesNotContain("reported");
        assertThat(WorldJson.fromJson(json, TurnAnswer.class).actionSpec().type()).isEqualTo("wait");
    }
}
