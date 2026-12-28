package com.pessimisticit.scarcity.world.engine;

import static com.pessimisticit.scarcity.world.engine.Room.ORBITER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.pessimisticit.scarcity.combat.Damage;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Appearance;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.Quality;
import com.pessimisticit.scarcity.world.model.Stash;
import com.pessimisticit.scarcity.world.model.Wielding;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import com.pessimisticit.scarcity.world.model.item.Weapon;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Items moving between stashes and the creatures that carry them, through whole advances (docs/items.md). */
class ItemsEngineTest {

    private static final String STASH = "entity:00000000-0000-4000-8000-0000000000c1";
    private static final String RAT = "entity:00000000-0000-4000-8000-0000000000c2";
    private static final String DAGGER = "item:00000000-0000-4000-8000-0000000000c3";
    private static final String CAP = "item:00000000-0000-4000-8000-0000000000c4";
    /**
     * The standard rules with this test's fixed-damage {@code strike} and combat's {@code damage}, which it triggers.
     */
    private static final Catalogue RULES = Catalogue.standard()
            .with(List.of(EffectEngineTest.Strike.INSTANCE), List.of(Damage.INSTANCE));

    /** A humanoid at (8, 4) played by orbital, a stash beside it with a dagger, and a rat at 1 hp holding a cap. */
    private static Store store() {
        Entity carrier = Room.state("""
                {"resourceKind":"entity","entityKind":"npc","prototype":"orbiter","name":"orbiter",
                 "category":"humanoid",
                  "position":{"x":8.0,"y":4.0},"radius":0.3,"mass":70000.0,
                  "actions":["wait","strike","pick-up","drop","equip","unequip"],
                 "controller":{"kind":"service","principal":"orbital"}}""");
        Item dagger = new ItemTemplate("dagger").of(450.0);
        Entity rat = Room.rat(null).withDamageable(true).withHp(1.0);
        return new Store(Room.area(10.0), RULES).put(ORBITER, carrier)
                .put(STASH, Stash.at(new Position(8.5, 4.0)).withMass(450.0))
                .putItem(STASH, DAGGER, dagger)
                .put(RAT, rat)
                .putItem(RAT, CAP, new ItemTemplate("leather-cap").of(350.0).withEquipped(true));
    }

    private static AdvanceResult act(Store store, String type, String key, String id) {
        ActionSpec spec = new ActionSpec(type, Room.object("{\"" + key + "\":\"" + id + "\"}"));
        return store.advance(Room.intent(spec), new ScriptedRandom().normal(0.0));
    }

    private static Map.Entry<String, Item> only(Map<String, Item> items) {
        assertThat(items).hasSize(1);
        return items.entrySet().iterator().next();
    }

    @Test
    void whatACreatureWearsIsItsWornArmourUntilItTakesItOff() {
        String armour = "item:00000000-0000-4000-8000-0000000000c5";
        Store store = store().putItem(STASH, armour, new ItemTemplate("leather-armour").of(6500.0));
        act(store, "pick-up", "item", armour);
        String carried = store.itemsIn(ORBITER).keySet().iterator().next();
        assertThat(((Creature) store.state(ORBITER)).wornProtection()).as("carried, not worn").isNull();

        act(store, "equip", "item", carried);
        Protection leather = ((Equippable) ItemPrototypes.standard().get("leather-armour")).protection();
        assertThat(((Creature) store.state(ORBITER)).wornProtection()).isEqualTo(leather);

        act(store, "unequip", "item", carried);
        assertThat(((Creature) store.state(ORBITER)).wornProtection()).isNull();
    }

    @Test
    void aPrizeIsNamedByItsStashAndMakesItsHolderMightyUntilItLetsGo() {
        String prize = "item:00000000-0000-4000-8000-0000000000c7";
        Store store = store().putItem(STASH, prize, new ItemTemplate("quintessence-of-scarcity").of(444.0));
        store.put(ORBITER, store.state(ORBITER).withAttributes(new Attributes(3.0, 10.0, 12.0, 5.0))
                .withSkills(Map.of("dodging", 2.0)));
        act(store, "pick-up", "item", prize);

        Creature holder = (Creature) store.state(ORBITER);
        assertThat(holder.might()).isEqualTo(4.0);
        assertThat(holder.attributes()).as("kept as they are").isEqualTo(new Attributes(3.0, 10.0, 12.0, 5.0));
        assertThat(holder.affected(11.0).attributes()).isEqualTo(new Attributes(3.0, 40.0, 48.0, 20.0));
        assertThat(holder.affected(11.0).skill("dodging")).isEqualTo(8.0);

        String held = store.itemsIn(ORBITER).keySet().iterator().next();
        act(store, "drop", "item", held);
        assertThat(((Creature) store.state(ORBITER)).might()).isNull();
        Map.Entry<String, Entity> there = store.entities().entrySet().stream()
                .filter(entry -> entry.getValue() instanceof Stash stash && stash.prize() != null).findFirst()
                .orElseThrow();
        assertThat(store.itemsIn(there.getKey())).containsKey(((Stash) there.getValue()).prize());
    }

    @Test
    void aQualityItemIsWornWithItsQualityWordAndDrawnWithItsQuality() {
        String sword = "item:00000000-0000-4000-8000-0000000000c6";
        Store store = store().putItem(STASH, sword, new ItemTemplate("longsword", Quality.FINE).of(1300.0));
        act(store, "pick-up", "item", sword);
        act(store, "equip", "item", store.itemsIn(ORBITER).keySet().iterator().next());

        Creature wearer = (Creature) store.state(ORBITER);
        assertThat(wearer.wearing()).containsExactly("fine-longsword");
        assertThat(wearer.appearance().equipment()).extracting(Appearance.Worn::overlay, Appearance.Worn::quality)
                .containsExactly(tuple("short-sword", "fine"));
    }

    @Test
    void pickingUpTheLastItemTakesTheStashWithItAndTheCarrierWearsAndDropsIt() {
        Store store = store();
        act(store, "pick-up", "item", DAGGER);

        assertThat(store.has(STASH)).as("a stash goes with its last item").isFalse();
        Map.Entry<String, Item> carried = only(store.itemsIn(ORBITER));
        assertThat(carried.getKey()).as("a new id in its new holder").isNotEqualTo(DAGGER);
        assertThat(carried.getValue().prototype()).isEqualTo("dagger");
        assertThat(store.area().time()).isEqualTo(11.0);

        act(store, "equip", "item", carried.getKey());
        assertThat(store.items().get(carried.getKey()).equipped()).isTrue();
        Creature wearer = (Creature) store.state(ORBITER);
        assertThat(wearer.wearing()).containsExactly("dagger");
        assertThat(wearer.wielding()).as("the dagger is its main-hand weapon")
                .isEqualTo(new Wielding(((Weapon) carried.getValue()).weapon(), carried.getValue().mass()));
        assertThat(wearer.appearance().equipment()).extracting(Appearance.Worn::overlay).containsExactly("dagger");

        act(store, "drop", "item", carried.getKey());
        assertThat(store.itemsIn(ORBITER)).isEmpty();
        assertThat(((Creature) store.state(ORBITER)).wearing()).as("dropped, no longer worn").isEmpty();
        assertThat(((Creature) store.state(ORBITER)).wielding()).as("and no longer wielded").isNull();
        assertThat(store.state(ORBITER).appearance().equipment()).isEmpty();
        String stash = store.entities().entrySet().stream().filter(entry -> entry.getValue() instanceof Stash)
                .map(Map.Entry::getKey).findFirst().orElseThrow();
        assertThat(store.state(stash).position()).isEqualTo(new Position(8.0, 4.0));
        Item dropped = only(store.itemsIn(stash)).getValue();
        assertThat(dropped.prototype()).isEqualTo("dagger");
        assertThat(dropped.equipped()).isFalse();
        assertThat(store.state(stash).mass()).isEqualTo(450.0);
    }

    @Test
    void theDeadLeaveWhatTheyCarriedInAStashWhereTheyFell() {
        Store store = store();
        act(store, "strike", "target", RAT);

        assertThat(store.has(RAT)).isFalse();
        assertThat(store.items()).doesNotContainKey(CAP);
        String stash = store.entities().entrySet().stream()
                .filter(entry -> entry.getValue() instanceof Stash && !entry.getKey().equals(STASH))
                .map(Map.Entry::getKey).findFirst().orElseThrow();
        assertThat(store.state(stash).position()).isEqualTo(new Position(2.0, 2.0));
        Item cap = only(store.itemsIn(stash)).getValue();
        assertThat(cap.prototype()).isEqualTo("leather-cap");
        assertThat(cap.equipped()).isFalse();
    }
}
