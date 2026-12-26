package com.pessimisticit.scarcity.world.seed;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Owner;
import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** An orbiter game a user makes (#576): the test area's room with new ids, its owner, the orbiter up for orbital. */
class OrbiterMakeTest {

    private static final Owner OWNER = new Owner("0b5c8a5e-3f0e-4c4e-9a0a-8f1f6f1f2f3f", "alice");

    private static OrbiterGame.Orbiter make(long seed) {
        return new OrbiterGame("abc123").make(OWNER, new SplittableRandom(seed));
    }

    @Test
    void theUserOwnsItAndTheOrbiterIsUpForOrbital() {
        OrbiterGame.Orbiter made = make(1);
        assertThat(List.of(made.game().owner(), made.game().seed().build())).containsExactly(OWNER, "abc123");
        assertThat(made.orbiter().controller()).isEqualTo(new Controller.Service("orbital"));
        assertThat(made.area().activeEntity().entity()).isEqualTo(made.orbiter().id());
        assertThat(made.area().time()).isZero();
        assertThat(made.area().pending()).extracting(turn -> turn.entity())
                .containsExactlyElementsOf(made.mice().stream().map(Entity::id).toList());
        assertThat(made.pillar().position()).isEqualTo(TestArea.PILLAR);
        assertThat(made.orbiter().position()).isEqualTo(TestArea.standard().orbiter().position());
        assertThat(made.walls()).hasSize(TestArea.standard().walls().size());
    }

    @Test
    void everyIdIsNewAndNoneIsTheTestAreas() {
        OrbiterGame.Orbiter first = make(1);
        OrbiterGame.Orbiter second = make(2);
        assertThat(List.of(first.game().id(), first.area().id())).doesNotContain(second.game().id(), second.area().id())
                .doesNotContain(WorldIds.GAME, WorldIds.AREA);
        assertThat(first.game().id()).startsWith("game:");
        List<String> ids = Stream
                .of(Stream.of(first.pillar(), first.orbiter()), first.mice().stream(), first.walls().stream())
                .flatMap(entities -> entities).map(Entity::id).toList();
        assertThat(ids).doesNotHaveDuplicates().allMatch(id -> id.startsWith("entity:"))
                .doesNotContain(WorldIds.ORBITER, WorldIds.PILLAR, WorldIds.MOUSE_1);
    }
}
