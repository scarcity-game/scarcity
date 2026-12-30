package com.pessimisticit.scarcity.world.model;

import static com.pessimisticit.scarcity.world.model.TestCells.wallCell;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ObjectNode;

class TurnRequestTest {

    private static final String AREA = "area:00000000-0000-4000-8000-000000000002";
    private static final String MOUSE = "entity:00000000-0000-4000-8000-000000000004";
    private static final String WALL = "entity:00000000-0000-4000-8000-000000000005";

    /** The mouse's turn, with {@code self} as its entity. */
    private static TurnRequest.Builder request(Entity self) {
        return TurnRequest.builder().area(AREA).entity(MOUSE).version(3).since(12.0).range(8.0).self(self);
    }

    @Test
    void aRequestReadsBackWithItsEntitiesAndCellsTyped() {
        Cell cell = wallCell();
        Entity mouse = Prototypes.standard().get("mouse").withActions(List.of("step", "wait"))
                .withPosition(new Position(0.5, 0.5)).withId(MOUSE);
        Entity wall = Materials.standard().get("granite").wall(cell).withId(WALL);
        TurnRequest request = request(mouse).entities(List.of(wall)).cells(List.of(cell)).build();

        TurnRequest read = WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(request), TurnRequest.class);

        assertThat(read.self().id()).isEqualTo(MOUSE);
        assertThat(read.self().actions()).containsExactly("step", "wait");
        assertThat(read.entities()).singleElement().satisfies(entity -> assertThat(entity.cell()).isEqualTo(cell.id()));
        assertThat(read.cells()).singleElement()
                .satisfies(readCell -> assertThat(readCell.kind()).isEqualTo(Cell.Kind.WALL));
        assertThat(read.area()).isEqualTo(AREA);
        assertThat(read.entity()).isEqualTo(MOUSE);
        assertThat(read.since()).isEqualTo(12.0);
        assertThat(read.version()).isEqualTo(3);
        assertThat(read.range()).isEqualTo(8.0);
    }

    @Test
    void theGamesFactionsComeWithTheTurnAndAbsentIsNone() {
        Entity mouse = Prototypes.standard().get("mouse").withPosition(new Position(0.5, 0.5)).withId(MOUSE);
        TurnRequest request = request(mouse).factions(Factions.standard()).build();
        assertThat(WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(request), TurnRequest.class).factions())
                .isEqualTo(Factions.standard());
        String without = WorldJson.MODEL.toJson(request(mouse).factions(null).build());
        assertThat(without).doesNotContain("factions");
        assertThat(WorldJson.MODEL.fromJson(without, TurnRequest.class).factions().byName()).isEmpty();
    }

    @Test
    void whatTheMobCarriesComesWithTheTurnInOrderAndAbsentIsNothing() {
        Entity goblin = Prototypes.standard().get("goblin").withPosition(new Position(0.5, 0.5)).withId(MOUSE);
        Item dagger = ItemPrototypes.standard().get("dagger").withEquipped(true)
                .withId("item:00000000-0000-4000-8000-000000000007").withVersion(1);
        Item potion = ItemPrototypes.standard().get("potion-of-healing")
                .withId("item:00000000-0000-4000-8000-000000000006").withVersion(1);
        String json = WorldJson.MODEL.toJson(request(goblin).items(List.of(dagger, potion)).build());
        assertThat(WorldJson.MODEL.fromJson(json, TurnRequest.class).items()).isEqualTo(List.of(dagger, potion));
        String without = WorldJson.MODEL.toJson(request(goblin).build());
        assertThat(without).doesNotContain("items");
        assertThat(WorldJson.MODEL.fromJson(without, TurnRequest.class).items()).isEmpty();
    }

    @Test
    void whatTheMobRemembersComesWithTheTurnAndAbsentIsNothing() {
        Entity mouse = Prototypes.standard().get("mouse").withPosition(new Position(0.5, 0.5)).withId(MOUSE);
        Memory memory = new Memory(List.of(new LastSeen(WALL, new Position(1.0, 2.0), 3.5)), null);
        String json = WorldJson.MODEL.toJson(request(mouse).memory(memory).build());
        assertThat(WorldJson.MODEL.fromJson(json, TurnRequest.class).memory()).isEqualTo(memory);
        ObjectNode old = (ObjectNode) WorldJson.MODEL.readTree(json);
        old.remove("memory");
        assertThat(WorldJson.MODEL.fromJson(old.toString(), TurnRequest.class).memory()).isEqualTo(Memory.NONE);
    }

    @Test
    void anUnknownKeyOfTheRequestOrItsMemoryIsIgnoredButNotOneOfAnEntity() {
        Entity mouse = Prototypes.standard().get("mouse").withPosition(new Position(0.5, 0.5)).withId(MOUSE);
        ObjectNode newer = WorldJson.MODEL.toObject(request(mouse).build());
        newer.put("weather", "rain");
        ((ObjectNode) newer.path("memory")).put("smelt", "blood");
        assertThat(WorldJson.MODEL.fromJson(newer.toString(), TurnRequest.class).memory()).isEqualTo(Memory.NONE);
        ((ObjectNode) newer.path("self")).put("weather", "rain");
        assertThatThrownBy(() -> WorldJson.MODEL.fromJson(newer.toString(), TurnRequest.class))
                .isInstanceOf(WorldJsonException.class).hasMessageContaining("weather: unknown key");
    }

    @Test
    void anUnknownKeyOfTheAnswerOrItsMindIsIgnoredButNotOneOfTheAction() {
        ActionSpec wait = new ActionSpec("wait", WorldJson.MODEL.toObject(Map.of("duration", 1.0)));
        TurnAnswer answer = new TurnAnswer(wait, null, new Mind(Mind.Mode.HUNT, 1.0, null, null));
        ObjectNode newer = WorldJson.MODEL.toObject(answer);
        newer.put("weather", "rain");
        ((ObjectNode) newer.path("mind")).put("mood", "sulky");
        assertThat(WorldJson.MODEL.fromJson(newer.toString(), TurnAnswer.class)).isEqualTo(answer);
        ((ObjectNode) newer.path("actionSpec")).put("weather", "rain");
        assertThatThrownBy(() -> WorldJson.MODEL.fromJson(newer.toString(), TurnAnswer.class))
                .isInstanceOf(WorldJsonException.class).hasMessageContaining("weather: unknown key");
    }

    @Test
    void selfMustBeTheTurnsEntity() {
        Entity other = Prototypes.standard().get("mouse").withId(WALL);
        assertThatThrownBy(() -> request(other).build())
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("self");
    }

    @Test
    void anAnswerWithoutReportedLeavesTheKeyOut() {
        ActionSpec wait = new ActionSpec("wait", WorldJson.MODEL.toObject(Map.of("duration", 1.0)));
        String json = WorldJson.MODEL.toJson(new TurnAnswer(wait, null, null));
        assertThat(json).doesNotContain("reported");
        assertThat(WorldJson.MODEL.fromJson(json, TurnAnswer.class).actionSpec().type()).isEqualTo("wait");
    }
}
