package com.pessimisticit.scarcity.world.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.codex.effect.Effects;
import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Amount;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Enchantment;
import com.pessimisticit.scarcity.world.model.Enchantment.Charges;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Uses;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.WornEnchantment;
import com.pessimisticit.scarcity.world.model.character.Characters;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** Enchanted items on whoever wears them (docs/items.md, "Enchantments"), by the real rules. */
class EnchantmentsTest {

    private static final String HERO = "entity:00000000-0000-4000-8000-000000000011";
    /** Before the hero's, so it is the foe's turn first. */
    private static final String STRIKER = "entity:00000000-0000-4000-8000-000000000001";
    private static final String RING = "item:00000000-0000-4000-8000-000000000021";
    private static final String OTHER = "item:00000000-0000-4000-8000-000000000022";
    private static final Controller USER = new Controller.User("00000000-0000-4000-8000-0000000000ff");
    private static final Controller FOE = new Controller.Service("foe");
    private static final double START = 10.0;
    private static final double HIT = 9.0;
    private static final double MEAN = 0.0;

    /** Two dodges, back in 100 s. */
    private static final Enchantment DODGING = Enchantment.charged("dodging", 2,
            new Charges(Uses.Use.DODGE, Amount.flat(2), 100.0));
    private static final Enchantment SHELL = Enchantment.charged("stone-shell", 1,
            new Charges(Uses.Use.ABSORB, Amount.share(0.5), 100.0));

    private static Creature hero() {
        Characters characters = Characters.standard();
        Creature made = (Creature) characters.make(characters.defaultChoice(), "hero", new SplittableRandom(7)).player()
                .withPosition(new Position(5.0, 4.0)).withController(USER);
        return made.withBloodColor(null).withWielding(null).withWornProtection(null).withWearing(List.of());
    }

    private static Item ring(Enchantment enchantment) {
        return ((Equippable) ItemPrototypes.standard().get("copper-ring")).withEnchantment(enchantment);
    }

    /** The hero alone, with {@code ring} in its pack. */
    private static Store store(Item ring) {
        return Room.walled(START).put(HERO, hero()).putItem(HERO, RING, ring);
    }

    private static void act(Store store, String type, String item) {
        store.advance(Intent.of(HERO, new ActionSpec(type, Room.object("{\"item\":\"" + item + "\"}")), USER),
                new SplittableRandom(1));
    }

    private static Creature hero(Store store) {
        return (Creature) store.state(HERO);
    }

    /** The hero, wearing a ring of {@code enchantment} it has just put on. */
    private static Creature wearing(Enchantment enchantment) {
        Store store = store(ring(enchantment));
        act(store, "equip", RING);
        return hero(store);
    }

    /** {@code hero} after a goblin strikes at it at {@code time}, with these draws and no others. */
    private static Creature struck(Creature hero, double time, double... draws) {
        Entity goblin = ((Creature) Prototypes.standard().get("goblin")).withBody(null).withBloodColor(null)
                .withController(FOE).withPosition(new Position(5.6, 4.0));
        Store store = Room.walled(time).put(HERO, hero).put(STRIKER, goblin)
                .putItem(HERO, RING, ring(hero.enchantments().getFirst().enchantment()).withEquipped(true));
        ScriptedRandom random = new ScriptedRandom().normal(draws);
        store.advance(Intent.of(STRIKER, Strike.specFor(HERO), FOE), random);
        assertThat(random.exhausted()).as("every scripted draw is drawn").isTrue();
        return hero(store);
    }

    @Test
    void itWorksWhileTheItemIsWornAndTheItemItselfNeverChanges() {
        Item ring = ring(Enchantment.changing("strength", 2, Map.of(Capacity.STRENGTH, 1.5)));
        assertThat(ring.name()).isEqualTo("copper ring of strength (2)");
        Store store = store(ring);
        double own = hero(store).attributes().strength();
        assertThat(hero(store).affected(START).attributes().strength()).as("in the pack").isEqualTo(own);
        act(store, "equip", RING);
        assertThat(hero(store).affected(START).attributes().strength()).isCloseTo(1.5 * own, within(1e-12));
        assertThat(hero(store).attributes().strength()).as("its own stays").isEqualTo(own);
        act(store, "unequip", RING);
        assertThat(hero(store).affected(START).attributes().strength()).isEqualTo(own);
        assertThat(hero(store).enchantments()).isEmpty();
        assertThat(((Equippable) store.items().get(RING)).enchantment()).isEqualTo(((Equippable) ring).enchantment());
    }

    @Test
    void oneThatIsUsedUpStartsEmptyAndFillsUpEvenlyOneWholeUseAtATime() {
        Creature hero = wearing(DODGING);
        double on = hero.enchantments().getFirst().charge().at();
        assertThat(hero.left(Uses.Use.DODGE, on)).isZero();
        assertThat(hero.left(Uses.Use.DODGE, on + 49.9)).isZero();
        assertThat(hero.left(Uses.Use.DODGE, on + 50)).isEqualTo(1.0);
        assertThat(hero.left(Uses.Use.DODGE, on + 100)).isEqualTo(2.0);
        assertThat(hero.left(Uses.Use.DODGE, on + 1000)).as("no more than it has").isEqualTo(2.0);
    }

    @Test
    void takingItOffAndPuttingItOnAgainLosesItsCharge() {
        Store store = store(ring(DODGING));
        store.put(HERO, ((Creature) hero().withPosition(new Position(5.0, 4.0))));
        act(store, "equip", RING);
        store.advance(Intent.of(HERO, Room.waitFor(60.0), USER), new SplittableRandom(1));
        assertThat(hero(store).left(Uses.Use.DODGE, store.area().time())).isEqualTo(1.0);
        act(store, "unequip", RING);
        act(store, "equip", RING);
        assertThat(hero(store).left(Uses.Use.DODGE, store.area().time())).isZero();
    }

    @Test
    void aRuleSpendsItAndItComesBack() {
        Creature hero = wearing(DODGING);
        double full = hero.enchantments().getFirst().charge().at() + 200;
        Creature one = struck(hero, full, HIT);
        assertThat(one.hp()).as("the blow would have hit").isEqualTo(one.maxHp());
        assertThat(one.left(Uses.Use.DODGE, full)).isEqualTo(1.0);
        Creature none = struck(one, full + 1, HIT);
        assertThat(none.left(Uses.Use.DODGE, full + 1)).isZero();
        Creature hurt = struck(none, full + 2, HIT, MEAN);
        assertThat(hurt.hp()).isLessThan(hurt.maxHp());
        assertThat(hurt.left(Uses.Use.DODGE, full + 99)).isEqualTo(1.0);
        assertThat(hurt.left(Uses.Use.DODGE, full + 100)).as("it fills up from the first one spent").isEqualTo(2.0);
    }

    @Test
    void whatAPotionGaveIsSpentFirst() {
        Creature worn = wearing(DODGING);
        double full = worn.enchantments().getFirst().charge().at() + 200;
        Creature both = (Creature) worn.withEffect(Effects.DODGING.at(1).on(worn.maxHp(), full), full);
        assertThat(both.left(Uses.Use.DODGE, full)).isEqualTo(3.0);
        Creature after = struck(both, full, HIT);
        assertThat(after.timedEffects(full)).isEmpty();
        assertThat(after.enchantments()).isEqualTo(worn.enchantments());
    }

    @Test
    void aShellTakesPartOfABlowWithWhatItHas() {
        Creature hero = wearing(SHELL);
        double on = hero.enchantments().getFirst().charge().at();
        assertThat(hero.left(Uses.Use.ABSORB, on + 1)).as("a hundredth of half its hp, not only whole ones")
                .isCloseTo(0.005 * hero.maxHp(), within(1e-9));
        Creature shielded = struck(hero, on + 100, HIT, MEAN);
        assertThat(shielded.hp()).isEqualTo(shielded.maxHp());
        assertThat(shielded.left(Uses.Use.ABSORB, on + 100)).isBetween(0.0, 0.499 * hero.maxHp());
    }

    @Test
    void ofTwoThatMultiplyOneNumberTheStrongerCountsAndHpGivenBackAddsUp() {
        Creature hero = hero().withEnchantments(List.of(
                worn(RING, Enchantment.changing("accuracy", 1, Map.of(Capacity.ACCURACY, 1.1))),
                worn(OTHER, Enchantment.changing("accuracy", 3, Map.of(Capacity.ACCURACY, 1.3)))));
        assertThat(hero.changed(Capacity.ACCURACY, 1.0, START)).isEqualTo(1.3);
        Enchantment mending = Enchantment.mending("regeneration", 1, Amount.share(0.01));
        Creature healing = hero().withEnchantments(List.of(worn(RING, mending), worn(OTHER, mending)));
        assertThat(healing.changed(Capacity.MENDING, 0.0, START)).isCloseTo(0.02 * healing.maxHp(), within(1e-12));
        Creature hurt = healing.struck(0.5 * healing.maxHp(), START);
        Creature plain = hero().struck(0.5 * healing.maxHp(), START);
        assertThat(hurt.asOf(START + 10).hp() - plain.asOf(START + 10).hp())
                .isCloseTo(0.2 * healing.maxHp(), within(1e-9));
    }

    private static WornEnchantment worn(String item, Enchantment enchantment) {
        return new WornEnchantment(item, enchantment, null);
    }

    @Test
    void itReadsBackAndKeepsItsChargeOnTheClockOfAnotherArea() {
        Creature hero = wearing(DODGING);
        assertThat(WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(hero), Entity.class)).isEqualTo(hero);
        Item ring = ring(DODGING);
        assertThat(WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(ring), Item.class)).isEqualTo(ring);
        double on = hero.enchantments().getFirst().charge().at();
        assertThat(hero.onClock(on, 5000.0).left(Uses.Use.DODGE, 5050.0)).isEqualTo(1.0);
    }
}
