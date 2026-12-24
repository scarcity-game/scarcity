package com.pessimisticit.scarcity.world.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

/** What an intelligence keeps in mind for a mob (docs/actions.md, "Memory"). */
class MindTest {

    private record Hunt(String mode, double since, Position goal) {
    }

    private record Other(String colour) {
    }

    private static final Hunt HUNT = new Hunt("hunt", 3.5, new Position(1.0, 2.0));

    @Test
    void itTravelsInTheAnswerAndTheMemoryAsAPlainObject() {
        Mind mind = Mind.of(HUNT);
        TurnAnswer answer = new TurnAnswer(new ActionSpec("wait", WorldJson.toObject(new Other("red"))), null, mind);
        String json = WorldJson.toJson(answer);
        assertThat(json).contains("\"mind\":{");
        assertThat(WorldJson.fromJson(json, TurnAnswer.class).mind()).isEqualTo(mind);
        Memory memory = new Memory(List.of(), mind);
        assertThat(WorldJson.fromJson(WorldJson.toJson(memory), Memory.class)).isEqualTo(memory);
        assertThat(WorldJson.toJson(Memory.NONE)).doesNotContain("mind");
    }

    @Test
    void itReadsAsWhatItWasWrittenAsAndAsNothingElse() {
        assertThat(Mind.of(HUNT).read(Hunt.class)).contains(HUNT);
        assertThat(Mind.of(HUNT).read(Other.class)).isEmpty();
    }

    @Test
    void oneTooLargeIsRefusedInAnAnswer() {
        String most = "x".repeat(Mind.MAX_BYTES - "{\"colour\":\"\"}".length());
        assertThat(Mind.of(new Other(most)).read(Other.class)).isPresent();
        assertThatThrownBy(() -> Mind.of(new Other(most + "x"))).hasMessageContaining("mind: must be at most 1024");
        String answer = "{\"actionSpec\":{\"type\":\"wait\",\"params\":{}},\"mind\":{\"colour\":\"" + most + "x\"}}";
        assertThatThrownBy(() -> WorldJson.fromJson(answer, TurnAnswer.class)).hasMessageContaining("at most 1024");
    }
}
