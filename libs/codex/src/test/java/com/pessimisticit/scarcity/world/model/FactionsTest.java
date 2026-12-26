package com.pessimisticit.scarcity.world.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Faction relations and foes (docs/creatures.md, "Factions"). */
class FactionsTest {

    private static final String GOBLIN = "entity:00000000-0000-4000-8000-000000000011";
    private static final String DOG = "entity:00000000-0000-4000-8000-000000000012";
    private static final String MOUSE = "entity:00000000-0000-4000-8000-000000000013";
    private static final String HERO = "entity:00000000-0000-4000-8000-000000000014";

    private static Entity goblin() {
        return Prototypes.standard().get("goblin").withId(GOBLIN);
    }

    private static Entity dog() {
        return Prototypes.standard().get("wild-dog").withId(DOG);
    }

    private static Entity mouse() {
        return Prototypes.standard().get("mouse").withId(MOUSE);
    }

    private static Entity hero() {
        return new Player("mouse", "hero").withFaction("goblin").withId(HERO);
    }

    @Test
    void theStandardRelationsAreTheFile() {
        assertThat(Factions.standard().byName()).containsOnlyKeys("goblin", "beast", "demon", "vermin", "swarm",
                "reptile",
                "winged", "giant", "undead", "aberration", "outlaw");
        assertThat(Factions.standard().byName().get("goblin").hostileTo()).containsExactly(Factions.PLAYER);
        assertThat(Factions.standard().byName().get("demon").hostileTo()).containsExactly(Factions.PLAYER, "angel");
        assertThat(Factions.standard().byName().get("vermin")).isEqualTo(Faction.NEUTRAL);
    }

    @Test
    void aPlayerIsOnThePlayersSideWhateverItsFaction() {
        assertThat(hero().side()).isEqualTo(Factions.PLAYER);
        assertThat(goblin().side()).isEqualTo("goblin");
        assertThat(Prototypes.standard().get("pillar").side()).isNull();
    }

    @Test
    void aFactionAttacksTheSidesItIsHostileToAndNoOthers() {
        Factions standard = Factions.standard();
        assertThat(standard.hostile(goblin(), hero())).isTrue();
        assertThat(standard.hostile(goblin(), dog())).isFalse();
        assertThat(standard.hostile(goblin(), goblin().withId(DOG))).isFalse();
        assertThat(standard.hostile(mouse(), hero())).isFalse();
        Factions arena = new Factions(Map.of("goblin", new Faction(List.of("beast"))));
        assertThat(arena.hostile(goblin(), dog())).isTrue();
        assertThat(arena.hostile(goblin(), hero())).isFalse();
        assertThat(arena.hostile(dog(), goblin())).as("beast isn't listed: neutral").isFalse();
    }

    @Test
    void aNeutralStrikesBackAtItsFoes() {
        Entity bitten = mouse().withFoe(DOG);
        assertThat(Factions.standard().hostile(bitten, dog())).isTrue();
        assertThat(Factions.standard().hostile(bitten, goblin())).isFalse();
    }

    @Test
    void foesAreKeptInOrderOnceEach() {
        Entity bitten = mouse().withFoe(DOG).withFoe(GOBLIN);
        assertThat(bitten.withFoe(DOG)).isSameAs(bitten);
        assertThat(bitten.foes()).containsExactly(DOG, GOBLIN);
        Entity read = WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(bitten), Entity.class);
        assertThat(read.foes()).containsExactly(DOG, GOBLIN);
        assertThat(WorldJson.MODEL.toJson(mouse())).doesNotContain("foes");
        assertThatThrownBy(() -> mouse().withFoe("area:00000000-0000-4000-8000-000000000001"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aGameHasItsOwnRelationsOrTheStandardOnes() {
        Game plain = new Game("Dive game");
        assertThat(plain.factions().byName()).isEmpty();
        assertThat(plain.relations()).isEqualTo(Factions.standard());
        assertThat(WorldJson.MODEL.toJson(plain)).doesNotContain("factions");

        Factions arena = new Factions(Map.of("goblin", new Faction(List.of("beast")),
                "beast", new Faction(List.of("goblin"))));
        Game game = plain.withFactions(arena);
        Game read = WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(game), Game.class);
        assertThat(read.factions()).isEqualTo(arena);
        assertThat(read.relations()).isEqualTo(arena);
    }

    @Test
    void aSideListedTwiceIsAnError() {
        assertThatThrownBy(() -> new Faction(List.of("player", "player")))
                .hasMessage("hostileTo: 'player' is listed twice");
    }
}
