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
import com.pessimisticit.scarcity.world.model.mob.Mobs;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
    @CsvSource({"goblin,shriek", "kobold,yap", "ogre,bellow", "bandit,yell", "wolf,howl", "lion,roar",
        "brown-bear,growl", "wild-boar,squeal", "crow,caw", "cave-drake,screech", "imp,cackle", "ghost,moan"})
    void oneWithAVoiceYellsInItWhereItStands(String prototype, String voice) {
        Actor self = mob(prototype);
        BoundAction<?> yell = CATALOGUE.start(YELL, self);
        assertThat(yell.onStart(self)).singleElement().satisfies(call -> assertThat((Record) call.params())
                .isEqualTo(new Noise.Params(Noise.Kind.YELL, Yell.LOUDNESS, new Position(8.0, 4.0), null, ORBITER,
                        voice)));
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
    void jackalsDifferButEachKeepsItsVoice() {
        Set<String> voices = new HashSet<>();
        for (int i = 0; i < 50; i++) {
            Species jackal = (Species) Mobs.standard().prototype("jackal").orElseThrow()
                    .withId(String.format("entity:00000000-0000-4000-8000-%012d", i));
            assertThat(((Species) jackal.withHp(1.0)).voice()).isEqualTo(jackal.voice());
            voices.add(jackal.voice());
        }
        assertThat(voices).containsExactlyInAnyOrder("howl", "bark", "gecker");
    }

    @Test
    void everyCharacterCan() {
        assertThat(Characters.ACTIONS).contains(Yell.NAME);
    }

    @Test
    void aYellTakesTimeSoNobodyYellsForEverInAnInstant() {
        BoundAction<?> yell = CATALOGUE.start(YELL, mob("goblin"));
        assertThat(yell.instant()).isFalse();
        assertThat(yell.duration(mob("goblin"))).isEqualTo(Yell.DURATION).isPositive();
    }
}
