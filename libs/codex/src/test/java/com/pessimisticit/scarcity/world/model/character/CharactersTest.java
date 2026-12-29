package com.pessimisticit.scarcity.world.model.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pessimisticit.scarcity.world.model.Appearances;
import com.pessimisticit.scarcity.world.model.AttributeGains;
import com.pessimisticit.scarcity.world.model.Content;
import com.pessimisticit.scarcity.world.model.Corpse;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class CharactersTest {

    private static final Characters CHARACTERS = Characters.standard();
    private static final CharacterChoice HUMAN_FIGHTER = new CharacterChoice("human", "fighter", "adventurer");

    @Test
    void theDefaultIsAHumanFighterAdventurer() {
        assertThat(CHARACTERS.defaultChoice()).isEqualTo(HUMAN_FIGHTER);
    }

    @Test
    void aNewCharacterIsALevelOneHumanFighterWithItsBackgroundsSkillsAndItsClassesAptitudes() {
        Player player = CHARACTERS.make(HUMAN_FIGHTER, "alice", new SplittableRandom(1)).player();
        assertThat(player.prototype()).isEqualTo("human");
        assertThat(player.name()).isEqualTo("alice");
        assertThat(player.characterClass()).isEqualTo("fighter");
        assertThat(player.background()).isEqualTo("adventurer");
        assertThat(player.category()).isEqualTo("humanoid");
        assertThat(player.attributes().level()).isEqualTo(1.0);
        assertThat(player.damageable()).isTrue();
        assertThat(player.hp()).isEqualTo(player.maxHp()).isPositive();
        assertThat(player.skills()).as("the adventurer's").containsOnlyKeys("swords", "armour", "shields",
                "dodging");
        assertThat(player.skillPoints()).as("none until it levels").isNull();
        assertThat(player.aptitude("shields")).as("the fighter's, a human's modifier being 1").isEqualTo(1.1);
        assertThat(player.aptitude("throwing")).isEqualTo(0.9);
        assertThat(player.aptitude("staves")).as("not listed: 1.0").isEqualTo(1.0);
        assertThat(player.attributeGains()).as("the human's").isEqualTo(new AttributeGains(0.15, 0.15, 0.15));
        assertThat(player.actions()).isEqualTo(Characters.ACTIONS);
        assertThat(player.naturalWeapon()).isNotNull();
        assertThat(player.appearance()).as("its race's, from appearances.json").isNotNull();
    }

    @Test
    void anAdventurerWearsAndWieldsItsKit() {
        Characters.Character character = CHARACTERS.make(HUMAN_FIGHTER, "alice", new SplittableRandom(1));
        assertThat(character.items()).extracting(Item::prototype)
                .containsExactly("short-sword", "buckler", "leather-armour", "leather-cap", "leather-boots",
                        "potion-of-healing");
        assertThat(character.items()).filteredOn(item -> !item.slots().isEmpty()).allMatch(Item::equipped);
        assertThat(character.items()).allMatch(item -> item.id().startsWith("item:"));
        Player player = character.player();
        assertThat(player.wielding()).as("the short sword, in its main hand").isNotNull();
        assertThat(player.wielding().weapon().skill()).isEqualTo("swords");
        assertThat(player.wearing()).hasSize(5);
        assertThat(player.wornProtection()).isNotNull();
        assertThat(player.availableActions()).as("the buckler offers its bash").contains("bash");
    }

    @Test
    void theSameSeedMakesTheSameCharacterAndAnotherVariesIt() {
        Characters.Character first = CHARACTERS.make(HUMAN_FIGHTER, "alice", new SplittableRandom(7));
        Characters.Character again = CHARACTERS.make(HUMAN_FIGHTER, "alice", new SplittableRandom(7));
        Characters.Character other = CHARACTERS.make(HUMAN_FIGHTER, "alice", new SplittableRandom(8));
        assertThat(again.player().mass()).isEqualTo(first.player().mass());
        assertThat(again.player().attributes()).isEqualTo(first.player().attributes());
        assertThat(again.items()).isEqualTo(first.items());
        assertThat(other.player().mass()).isNotEqualTo(first.player().mass());
        assertThat(other.player().attributes().strength()).isNotEqualTo(first.player().attributes().strength());
    }

    @Test
    void anUnknownRaceClassOrBackgroundIsRefusedNamingTheKnownOnes() {
        assertThatThrownBy(() -> CHARACTERS.check(new CharacterChoice("elf", "fighter", "adventurer")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("race").hasMessageContaining("human");
        assertThatThrownBy(() -> CHARACTERS.make(new CharacterChoice("human", "wizard", "adventurer"), "alice",
                new SplittableRandom(1)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("characterClass")
                .hasMessageContaining("fighter");
        assertThatThrownBy(() -> CHARACTERS.check(new CharacterChoice("human", "fighter", "noble")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("background");
    }

    @Test
    void aCatalogueNamingOneTwiceIsRefused() {
        Content content = Content.get();
        Race human = content.races().getFirst();
        assertThatThrownBy(() ->
                new Characters(List.of(human, human), content.characterClasses(), content.backgrounds()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("listed twice");
    }

    @Test
    void aDeadCharacterLeavesACorpseThatIsDrawnAsItsRace() {
        Characters characters = Characters.standard();
        Player player = characters.make(characters.defaultChoice(), "alice", new SplittableRandom(1)).player();
        Corpse corpse = Corpse.of((Creature) player.<Player>withPosition(new Position(1.0, 1.0)));
        assertThat(corpse.name()).isEqualTo("alice corpse");
        assertThat(corpse.appearance()).isEqualTo(Appearances.standard().of("human").orElseThrow());
        assertThat(WorldJson.MODEL.toJson(corpse)).contains("\"of\":\"human\"");
    }
}
