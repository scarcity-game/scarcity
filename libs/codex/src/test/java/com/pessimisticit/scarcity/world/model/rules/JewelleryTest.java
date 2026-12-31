package com.pessimisticit.scarcity.world.model.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Content;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** Amulets and the jewellery of kits (docs/items.md, "Enchantments"). */
class JewelleryTest {

    private static final SpawnTable DUNGEON = SpawnTable.of(SpawnTable.DUNGEON);

    private static Equippable item(String prototype) {
        return (Equippable) ItemPrototypes.standard().get(prototype);
    }

    @Test
    void anAmuletsKindsAreTheTwoThatAnswerDamageAndNothingElseHasThem() {
        List<EnchantmentKind> kinds = Content.get().enchantments();
        assertThat(kinds.stream().filter(kind -> kind.fits(item("amulet")))
                .map(kind -> kind.enchantmentOf().at(1).name())).containsExactly("swing-back", "save-soul");
        for (String other : List.of("copper-ring", "copper-bracelet", "short-sword", "leather-armour")) {
            assertThat(kinds.stream().filter(kind -> kind.fits(item(other)))
                    .map(kind -> kind.enchantmentOf().at(1).name())).doesNotContain("swing-back", "save-soul");
        }
    }

    @Test
    void theJewelleryOfAKitIsEnchantedAndOtherGearStaysAsItIs() {
        SplittableRandom rng = new SplittableRandom(1);
        for (int depth = 0; depth <= 12; depth++) {
            Equippable amulet = (Equippable) DUNGEON.jewelled(rng, item("amulet").withEquipped(true), depth);
            assertThat(amulet.enchantment().name()).isIn("swing-back", "save-soul");
            assertThat(amulet.equipped()).isTrue();
            assertThat(((Equippable) DUNGEON.jewelled(rng, item("copper-ring"), depth)).enchantment()).isNotNull();
        }
        Item sword = item("short-sword");
        long before = new SplittableRandom(3).nextLong();
        SplittableRandom untouched = new SplittableRandom(3);
        assertThat(DUNGEON.jewelled(untouched, sword, 4)).isSameAs(sword);
        assertThat(untouched.nextLong()).as("no draw").isEqualTo(before);
    }
}
