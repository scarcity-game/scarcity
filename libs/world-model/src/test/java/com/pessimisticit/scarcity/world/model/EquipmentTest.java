package com.pessimisticit.scarcity.world.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** Categories, slots and equipped items on the wire (docs/resources.md, "Equipment"). */
class EquipmentTest {

    @Test
    void aCreatureWritesItsCategorysSlotsAndNeverReadsThemBack() {
        Entity goblin = new EntityTemplate("goblin").at(new Position(1.0, 2.0));
        String json = WorldJson.toJson(goblin);
        assertThat(json).contains("\"category\":\"humanoid\"")
                .contains("\"slots\":[\"hand.main\",\"hand.off\",\"head\",\"neck\",\"body\",\"cloak\",\"bracelet\","
                        + "\"ring\",\"hands\",\"legs\",\"boots\"]");
        String forged = json.replace("\"slots\":[\"hand.main\"", "\"slots\":[\"barding\",\"hand.main\"");
        assertThat(((Creature) WorldJson.fromJson(forged, Entity.class)).slots()).doesNotContain(Slot.BARDING);
        assertThat(WorldJson.toJson(new EntityTemplate("mouse").at(new Position(1.0, 2.0)))).doesNotContain("slots");
        assertThatThrownBy(() -> WorldJson.fromJson(json.replace("\"humanoid\"", "\"centaur\""), Entity.class))
                .hasMessageContaining("category: unknown 'centaur'");
    }

    @Test
    void onlyAUniqueItemHasSlotsAndOnlyAnItemWithSlotsIsEquipped() {
        Item club = new ItemTemplate("great-club").of(4000.0);
        assertThat(club.slots()).containsExactly(Slot.HAND_MAIN, Slot.HAND_OFF);
        assertThat(WorldJson.toJson(club)).doesNotContain("equipped");
        assertThat(WorldJson.toJson(club.withEquipped(true))).contains("\"slots\":[\"hand.main\",\"hand.off\"],"
                + "\"weapon\":{\"skill\":\"clubs\"").endsWith("\"equipped\":true}");
        assertThat(club.withEquipped(true).withEquipped(false)).isEqualTo(club);
        Item pebble = new ItemTemplate("pebble").of(30.0);
        assertThatThrownBy(() -> pebble.withEquipped(true)).hasMessageContaining("equipped: an item with no slots");
        String counted = WorldJson.toJson(pebble).replace("}", ",\"slots\":[\"ring\"]}");
        assertThatThrownBy(() -> WorldJson.fromJson(counted, Item.class))
                .hasMessageContaining("slots: only a unique item has them");
    }
}
