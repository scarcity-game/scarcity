package com.pessimisticit.scarcity.world.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pessimisticit.scarcity.world.model.Mind.Mode;
import java.util.List;
import org.junit.jupiter.api.Test;

/** What an intelligence keeps in mind for a mob (docs/actions.md, "Memory"). */
class MindTest {

    private static final Mind FLEEING = new Mind(Mode.FLEE, 3.5, 0.3, new Position(1.0, 2.0));

    @Test
    void itTravelsInTheAnswerAndTheMemory() {
        String answer = WorldJson.MODEL.toJson(new TurnAnswer(new ActionSpec("wait",
                WorldJson.MODEL.toObject(new Area("a", 0.0))),
                null, FLEEING));
        assertThat(answer).contains("\"mode\":\"flee\"");
        assertThat(WorldJson.MODEL.fromJson(answer, TurnAnswer.class).mind()).isEqualTo(FLEEING);
        Memory memory = new Memory(List.of(), FLEEING);
        assertThat(WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(memory), Memory.class)).isEqualTo(memory);
        assertThat(WorldJson.MODEL.toJson(Memory.NONE)).doesNotContain("mind");
    }

    @Test
    void whatAnIntelligenceDoesNotNeedIsLeftOut() {
        String json = WorldJson.MODEL.toJson(new Mind(Mode.HUNT, 1.0, null, null));
        assertThat(json).isEqualTo("{\"mode\":\"hunt\",\"since\":1.0}");
        assertThat(WorldJson.MODEL.fromJson(json, Mind.class).goal()).isNull();
    }

    @Test
    void whenItWasLastAlarmedStaysWithItAndOneWithoutStillReads() {
        Mind alarmed = FLEEING.alarmedAt(8.0);
        assertThat(alarmed.in(Mode.HUNT, 9.0).toward(new Position(1.0, 1.0)).alarmed()).isEqualTo(8.0);
        assertThat(WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(alarmed), Mind.class)).isEqualTo(alarmed);
        assertThat(WorldJson.MODEL.fromJson("{\"mode\":\"hunt\",\"since\":1.0,\"nerve\":0.3}", Mind.class).alarmed())
                .isNull();
    }

    @Test
    void whatItHadWhenItLostItsWayStaysWithItInEveryModeUntilItIsDropped() {
        Mind stuck = FLEEING.stuckAt(6.5);
        assertThat(stuck.in(Mode.HUNT, 9.0).leaving(new Position(1.0, 1.0)).alarmedAt(9.0).stuck()).isEqualTo(6.5);
        assertThat(WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(stuck), Mind.class)).isEqualTo(stuck);
        assertThat(stuck.stuckAt(null)).isEqualTo(FLEEING);
    }

    @Test
    void anUnknownModeIsRefusedAndAnUnknownFieldIgnored() {
        assertThatThrownBy(() -> WorldJson.MODEL.fromJson("{\"mode\":\"sulk\",\"since\":1.0}", Mind.class))
                .hasMessageContaining("mode");
        assertThat(WorldJson.MODEL.fromJson("{\"mode\":\"hunt\",\"since\":1.0,\"colour\":\"red\"}", Mind.class))
                .isEqualTo(new Mind(Mode.HUNT, 1.0, null, null));
    }

    @Test
    void aModeKeepsItsTimeWhileItLastsAndDropsItsGoalWhenAsked() {
        assertThat(FLEEING.in(Mode.FLEE, 9.0)).isEqualTo(new Mind(Mode.FLEE, 3.5, 0.3, null));
        assertThat(FLEEING.in(Mode.HUNT, 9.0)).isEqualTo(new Mind(Mode.HUNT, 9.0, 0.3, null));
        assertThat(FLEEING.toward(null).goal()).isNull();
    }
}
