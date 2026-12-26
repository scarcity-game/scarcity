package com.pessimisticit.scarcity.world.model.rules;

import static com.pessimisticit.scarcity.world.model.rules.TestArea.ORBITER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.EntityTemplate;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.character.Characters;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** {@code yell} and who can (docs/actions.md, "Hearing"). */
class YellTest {

    private static final Catalogue CATALOGUE = Catalogue.standard();
    private static final ActionSpec YELL = new ActionSpec(Yell.NAME, TestArea.object("{}"));

    private static Actor mob(String prototype) {
        Entity mob = new EntityTemplate(prototype).at(new Position(8.0, 4.0));
        return TestArea.actor(ORBITER, mob, Map.of());
    }

    @ParameterizedTest
    @ValueSource(strings = {"goblin", "kobold", "ogre", "hill-giant", "wolf", "lion", "cave-bear", "wild-boar", "crow",
        "cave-drake", "ancient-dragon", "imp", "ghost"})
    void oneWithAVoiceYellsWhereItStands(String prototype) {
        Actor self = mob(prototype);
        BoundAction<?> yell = CATALOGUE.start(YELL, self);
        assertThat(yell.onStart(self)).singleElement().satisfies(call -> assertThat((Record) call.params())
                .isEqualTo(new Noise.Params(Noise.Kind.YELL, Yell.LOUDNESS, new Position(8.0, 4.0), null, ORBITER)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"grey-ooze", "zombie", "ghoul", "skeleton", "giant-rat", "giant-bat", "giant-spider",
        "fire-ant", "giant-beetle", "giant-centipede", "giant-wasp", "adder", "crocodile", "floating-eye", "toadstool"})
    void oneWithNoneCannot(String prototype) {
        Actor self = mob(prototype);
        assertThatThrownBy(() -> CATALOGUE.start(YELL, self)).isInstanceOf(InvalidAction.class)
                .hasMessageContaining("not in the entity's actions");
    }

    @Test
    void everyCharacterCan() {
        assertThat(Characters.ACTIONS).contains(Yell.NAME);
    }

    @Test
    void aYellTakesTimeSoNobodyYellsForEverInAnInstant() {
        BoundAction<?> yell = CATALOGUE.start(YELL, mob("goblin"));
        assertThat(yell.instant()).isFalse();
        assertThat(yell.duration(mob("goblin").entity())).isEqualTo(Yell.DURATION).isPositive();
    }
}
