package com.pessimisticit.scarcity.world.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pessimisticit.scarcity.codex.item.Longsword;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import com.pessimisticit.scarcity.world.model.item.Shield;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The item classes: their prototypes, how a stored item reads back, and the dump {@code content/sprites} checks. */
class ItemPrototypesTest {

    /**
     * Every item class's prototype as JSON, one per line: {@code content/sprites} reads it for the items' slots
     * ({@code npm test}). Rewrite it with {@code -Dgolden.update=true} when an item class changes.
     */
    private static final Path DUMP = Path.of("src/test/resources/golden/items.jsonl");

    @Test
    void aStoredItemReadsBackAsItsClassWithItsOwnValues() {
        Item sword = ItemPrototypes.standard()
                .get(Longsword.PROTOTYPE).<Item>withId("item:00000000-0000-4000-8000-000000000001")
                .withEquipped(true);
        String json = WorldJson.MODEL.toJson(sword).replace("\"damage\":2.8", "\"damage\":3.1");

        Resource read = WorldJson.MODEL.fromJson(json, Resource.class);

        assertThat(read).isInstanceOf(Longsword.class);
        assertThat(((Longsword) read).weapon().damage()).as("the stored value, not the class's").isEqualTo(3.1);
        assertThat(((Item) read).equipped()).isTrue();
        assertThat(WorldJson.MODEL.toJson(read)).isEqualTo(json);
    }

    @Test
    void anItemOfNoClassDoesNotRead() {
        String json = "{\"resourceKind\":\"item\",\"prototype\":\"nonesuch\",\"name\":\"nonesuch\","
                + "\"measure\":\"unique\",\"mass\":1.0}";

        assertThatThrownBy(() -> WorldJson.MODEL.fromJson(json, Resource.class)).hasMessageContaining("nonesuch");
    }

    @Test
    void aShieldOffersBashAndAThingThatCantBeWornIsNeverEquipped() {
        assertThat(((Equippable) ItemPrototypes.standard().get("buckler")).actions()).containsExactly(Shield.BASH);
        assertThat(((Equippable) ItemPrototypes.standard().get("longsword")).actions()).isEmpty();
        assertThat(ItemPrototypes.standard().get("pebble").withEquipped(false).equipped()).isFalse();
        assertThatThrownBy(() -> ItemPrototypes.standard().get("pebble").withEquipped(true))
                .hasMessageContaining("pebble");
    }

    @Test
    void theDumpIsEveryItemClassAsItsPrototype() throws IOException {
        List<String> lines = ItemPrototypes.standard().all().values().stream().map(WorldJson.MODEL::toJson).toList();
        String text = String.join("\n", lines) + "\n";
        if (Boolean.getBoolean("golden.update")) {
            Files.writeString(DUMP, text, StandardCharsets.UTF_8);
            return;
        }
        assertThat(text).as(DUMP.toString()).isEqualTo(Files.readString(DUMP, StandardCharsets.UTF_8));
    }
}
