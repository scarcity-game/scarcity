package com.pessimisticit.scarcity.world.model.mob;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.pessimisticit.scarcity.codex.mob.Goblin;
import com.pessimisticit.scarcity.codex.mob.Kobold;
import com.pessimisticit.scarcity.world.model.Appearance;
import com.pessimisticit.scarcity.world.model.Appearances;
import com.pessimisticit.scarcity.world.model.Corpse;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Resource;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The mob classes: their prototypes, how they read back, and the dump {@code content/sprites} checks. */
class MobsTest {

    /**
     * Every mob class's prototype as JSON, one per line: {@code content/sprites} reads it as it reads the JSON
     * prototypes ({@code npm test}). Rewrite it with {@code -Dgolden.update=true} when a mob class changes.
     */
    private static final Path DUMP = Path.of("src/test/resources/golden/mobs.jsonl");

    @Test
    void everyMobClassIsAPrototypeOfAStandardFactionWithItsCategory() {
        for (Species species : Mobs.standard().all().values()) {
            String name = species.prototype();
            assertThat(Prototypes.standard().get(name)).as(name).isSameAs(species);
            assertThat(Factions.standard().byName()).as(name).containsKey(species.faction());
            assertThat(species.faction()).as(name).isEqualTo(species.factionName());
            assertThat(species.appearance().category()).as(name).isEqualTo(species.category());
            assertThat(Appearances.standard().of(name)).as(name + " is a class, not in appearances.json").isEmpty();
        }
    }

    @Test
    void aStoredMobReadsBackAsItsClassWithTheClassAppearance() {
        Entity goblin = Prototypes.standard().get(Goblin.PROTOTYPE).withPosition(new Position(1, 2));
        String json = WorldJson.MODEL.toJson(goblin);
        String tampered = json.replace("\"#7f9a4a\"", "\"#000000\"");

        Resource read = WorldJson.MODEL.fromJson(tampered, Resource.class);

        assertThat(read).isInstanceOf(Goblin.class);
        assertThat(((Entity) read).appearance()).isEqualTo(goblin.appearance());
        assertThat(goblin.appearance().colours()).containsEntry("skin", "#7f9a4a");
        assertThat(WorldJson.MODEL.toJson(read)).isEqualTo(json);
    }

    @Test
    void aCorpseHasItsCreaturesAppearanceAtEveryStageAndOnTheWire() {
        Species goblin = (Species) Prototypes.standard().get(Goblin.PROTOTYPE).withPosition(new Position(1, 2));
        Corpse corpse = Corpse.of(goblin);

        for (String stage : Corpse.STAGES) {
            Entity aged = corpse.atStage(stage);
            assertThat(aged.appearance()).as(stage).isEqualTo(goblin.appearance());
            Entity read = (Entity) WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(aged), Resource.class);
            assertThat(read.appearance()).as(stage + " read back").isEqualTo(goblin.appearance());
        }
    }

    @Test
    void theDumpIsEveryMobClassAsItsPrototype() throws IOException {
        List<String> lines = Mobs.standard().all().values().stream().map(WorldJson.MODEL::toJson).toList();
        String text = String.join("\n", lines) + "\n";
        if (Boolean.getBoolean("golden.update")) {
            Files.writeString(DUMP, text, StandardCharsets.UTF_8);
            return;
        }
        assertThat(text).as(DUMP.toString()).isEqualTo(Files.readString(DUMP, StandardCharsets.UTF_8));
    }

    @Test
    void aQualityItemIsDrawnWithItsQualityAndStillOffersItsActions() {
        Creature goblin = ((Creature) Prototypes.standard().get(Goblin.PROTOTYPE))
                .withWearing(List.of("fine-longsword", "leather-armour", "masterwork-leather-gloves"));

        assertThat(goblin.appearance().equipment()).extracting(Appearance.Worn::overlay, Appearance.Worn::quality)
                .containsExactly(
                        tuple("short-sword", "fine"), tuple("leather-armour", null), tuple("gloves", "masterwork"));
        assertThat(goblin.availableActions()).isEqualTo(((Creature) Prototypes.standard().get(Goblin.PROTOTYPE))
                .withWearing(
                List.of("longsword", "leather-armour", "leather-gloves")).availableActions());
    }

    @Test
    void armourRecoloursOnlyTheSlotsTheWearerHasAndWhatItWearsIsDrawnInItsOwnColours() {
        Creature goblin = ((Creature) Prototypes.standard().get(Goblin.PROTOTYPE))
                .withWearing(List.of("dagger", "leather-armour"));
        Creature kobold = ((Creature) Prototypes.standard().get(Kobold.PROTOTYPE))
                .withWearing(List.of("leather-armour"));

        assertThat(goblin.appearance().colours())
                .containsEntry("primary", "#7a5534")
                .containsEntry("secondary", "#a3783f")
                .containsEntry("skin", "#7f9a4a");
        assertThat(goblin.appearance().equipment()).extracting(Appearance.Worn::overlay)
                .containsExactly("dagger", "leather-armour");
        assertThat(goblin.appearance().equipment().getFirst().colours()).containsEntry("body", "#c9ccd1");
        assertThat(kobold.appearance().colours()).as("smallfolk has no primary: its colours stay")
                .isEqualTo(Prototypes.standard().get(Kobold.PROTOTYPE).appearance().colours());

        Entity read = (Entity) WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(goblin), Resource.class);
        assertThat(read.appearance()).isEqualTo(goblin.appearance());
    }
}
