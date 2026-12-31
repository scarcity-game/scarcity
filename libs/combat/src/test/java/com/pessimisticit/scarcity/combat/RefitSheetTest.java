package com.pessimisticit.scarcity.combat;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Enchantment;
import com.pessimisticit.scarcity.world.model.Equipment;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Refit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The sheet of a creature as it would be with an item on or off ({@link Refit}). */
class RefitSheetTest {

    private static final String SELF = "entity:00000000-0000-4000-8000-000000000030";

    private AreaView areaView;

    private static Item item(String prototype) {
        return ItemPrototypes.standard().get(prototype);
    }

    private static Item worn(String prototype) {
        return (Item) item(prototype).withEquipped(true);
    }

    private static String id(int number) {
        return "item:00000000-0000-4000-8000-00000000003" + number;
    }

    /** A goblin that holds {@code held}, as the engine has it; their ids are {@link #id} of 1 and up. */
    private Refit goblin(Item... held) {
        List<Item> items = new ArrayList<>();
        for (Item each : held) {
            items.add(each.withId(id(items.size() + 1)));
        }
        Creature goblin = (Creature) Prototypes.standard().get("goblin").withPosition(new Position(1.0, 1.0))
                .withAttributes(new Attributes(2.0, 4.0, 4.0, 4.0)).withId(SELF);
        Creature dressed = new Equipment(goblin, items).refreshed(0.0);
        areaView = AreaView.of("area:test", new Area("Test room", 5.0), Map.of(SELF, dressed)).holding(dressed, items);
        return new Refit(areaView, dressed);
    }

    private static CreatureSheet sheet(Refit.Refitted refitted) {
        return CreatureSheet.of(refitted.areaView(), SELF, Combat.standard());
    }

    private CreatureSheet now() {
        return CreatureSheet.of(areaView, SELF, Combat.standard());
    }

    private static CreatureSheet.ActionSheet strike(CreatureSheet sheet) {
        return sheet.actions().stream().filter(each -> each.action().equals("strike")).findFirst().orElseThrow();
    }

    @Test
    void aTwoHandedWeaponTakesOffSwordAndShield() {
        Refit refit = goblin(worn("short-sword"), worn("buckler"), item("greatsword"));
        Refit.Refitted refitted = refit.equipped(id(3));

        assertThat(refitted.unequipped()).containsExactly(id(1), id(2));
        CreatureSheet after = sheet(refitted);
        assertThat(strike(after).description().blow().weapon()).isEqualTo("greatsword");
        assertThat(now().defence().shield()).isNotNull();
        assertThat(after.defence().shield()).isNull();
        assertThat(areaView.peekItem(id(1)).equipped()).as("nothing stored changes").isTrue();
        assertThat(areaView.peekItem(id(3)).equipped()).isFalse();
    }

    @Test
    void armourChangesEvasionAndMitigation() {
        Refit refit = goblin(item("plate-armour"));
        CreatureSheet after = sheet(refit.equipped(id(1)));

        assertThat(after.defence().mitigation().getFirst().armour().value())
                .isGreaterThan(now().defence().mitigation().getFirst().armour().value());
        assertThat(after.defence().evasion().value()).isLessThan(now().defence().evasion().value());
    }

    @Test
    void anEnchantmentCounts() {
        Enchantment sight = Enchantment.changing("eagle-eyes", 1, Map.of(Capacity.VISION, 1.5));
        Refit refit = goblin((Item) ((Equippable) item("amulet")).withEnchantment(sight));
        CreatureSheet after = sheet(refit.equipped(id(1)));

        assertThat(after.senses().vision().value()).isEqualTo(1.5 * now().senses().vision().value());
    }

    @Test
    void takingOffGivesBackWhatWasThere() {
        Refit refit = goblin(worn("short-sword"));
        Refit.Refitted refitted = refit.unequipped(id(1));

        assertThat(refitted.unequipped()).containsExactly(id(1));
        assertThat(strike(sheet(refitted)).description().blow().weapon()).isNull();
        assertThat(strike(now()).description().blow().weapon()).isEqualTo("short sword");
    }
}
