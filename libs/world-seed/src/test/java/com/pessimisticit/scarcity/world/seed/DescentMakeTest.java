package com.pessimisticit.scarcity.world.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Owner;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.character.CharacterChoice;
import com.pessimisticit.scarcity.world.model.character.Characters;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** A descent a user starts (#1508): their character, with its gear, up on depth 0's stairs up. */
class DescentMakeTest {

    private static final LevelShape.Ranges SMALL = new LevelShape.Ranges(20.0, 30.0, 15.0, 22.0, 1.0, 1.3);
    private static final Owner OWNER = new Owner("0b5c8a5e-3f0e-4c4e-9a0a-8f1f6f1f2f3f", "alice");

    private static DungeonStart make(CharacterChoice choice) {
        SplittableRandom rng = new SplittableRandom(1);
        return new DescentGame(Characters.standard()).make(new DescentGame.Options(choice), OWNER,
                new Levels(SMALL, SpawnTable.of(SpawnTable.DUNGEON)).make(0, rng), rng, "abc123");
    }

    @Test
    void theOwnersDefaultCharacterIsUpOnTheStairsWearingItsKit() {
        DungeonStart descent = make(null);
        assertThat(descent.game().owner()).isEqualTo(OWNER);
        assertThat(descent.traveller().creature()).isInstanceOfSatisfying(Player.class, player -> {
            assertThat(player.name()).isEqualTo("alice");
            assertThat(player.characterClass()).isEqualTo("fighter");
            assertThat(player.controller()).isEqualTo(new Controller.User(OWNER.sub()));
            assertThat(player.position()).isEqualTo(descent.level().up());
            assertThat(player.actions()).contains("strike", "traverse");
        });
        assertThat(descent.traveller().items()).filteredOn(item -> !item.slots().isEmpty()).isNotEmpty()
                .allMatch(Item::equipped);
        assertThat(descent.area().activeEntity().entity()).isEqualTo(descent.traveller().creature().id());
        assertThat(descent.mobs()).as("the main dungeon's").isNotEmpty();
    }

    @Test
    void aNameOfTheirOwnReplacesTheUsernameAndNothingElse() {
        DungeonStart named = make(new CharacterChoice("human", "fighter", "adventurer", "Bob the Bold"));
        assertThat(named.traveller().creature().name()).isEqualTo("Bob the Bold");
        assertThat(named.game().owner().username()).isEqualTo("alice");
        assertThat(named.traveller().creature().withName("alice")).as("no draw depends on it")
                .isEqualTo(make(null).traveller().creature());
    }

    @Test
    void anUnknownRaceMakesNoGame() {
        assertThatThrownBy(() -> make(new CharacterChoice("elf", "fighter", "adventurer")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("elf");
    }
}
