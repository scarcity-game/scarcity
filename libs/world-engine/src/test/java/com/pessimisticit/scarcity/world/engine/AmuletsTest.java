package com.pessimisticit.scarcity.world.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.combat.Throw;
import com.pessimisticit.scarcity.world.model.Content;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Enchantment;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Npc;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Uses;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.WornEnchantment;
import com.pessimisticit.scarcity.world.model.character.Characters;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.DoubleStream;
import org.junit.jupiter.api.Test;

/** An amulet's answers to damage in whole advances, by the real rules. */
class AmuletsTest {

    private static final String ONE = "entity:00000000-0000-4000-8000-000000000001";
    private static final String TWO = "entity:00000000-0000-4000-8000-000000000011";
    private static final String THREE = "entity:00000000-0000-4000-8000-000000000012";
    private static final Controller FOE = new Controller.Service("foe");
    private static final Controller USER = new Controller.User("00000000-0000-4000-8000-0000000000ff");
    private static final double START = 10.0;
    private static final double HIT = 9.0;
    private static final double MEAN = 0.0;

    /** The walled room, with someone in it for whom time passes. */
    private static Store room() {
        return Room.walled(START).put("entity:00000000-0000-4000-8000-0000000000aa",
                new Npc("onlooker", "onlooker").withPosition(new Position(9.0, 7.0)).withMass(70_000.0)
                        .withRadius(0.3));
    }

    private static Creature goblin(double x) {
        Entity goblin = ((Creature) Prototypes.standard().get("goblin")).withBody(null).withBloodColor(null)
                .withController(FOE).withPosition(new Position(x, 4.0));
        return (Creature) goblin.withMaxHp(100.0).withHp(100.0);
    }

    private static Enchantment enchantment(String name) {
        return Content.get().enchantments().stream().map(kind -> kind.enchantmentOf().at(1))
                .filter(each -> each.name().equals(name)).findFirst().orElseThrow();
    }

    /** {@code creature} wearing a full amulet of {@code name}, put into {@code store} as {@code id}. */
    private static Store wearing(Store store, String id, Creature creature, String name) {
        String item = id.replace("entity:", "item:");
        Enchantment enchantment = enchantment(name);
        String prototype = name.equals("cleaving") ? "short-sword" : "amulet";
        store.put(id, creature.withEnchantments(List.of(
                new WornEnchantment(item, enchantment, new WornEnchantment.Charge(1.0, 0.0)))));
        return store.putItem(id, item, ((Equippable) ItemPrototypes.standard().get(prototype))
                .withEnchantment(enchantment).withEquipped(true));
    }

    /** Advances by {@code intent} with exactly these gaussians: each damage draw takes a uniform too. */
    private static void advance(Store store, Intent intent, double... draws) {
        ScriptedRandom random = new ScriptedRandom().normal(draws);
        DoubleStream.of(draws).filter(draw -> draw == MEAN).forEach(_ -> random.uniform(0.9));
        store.advance(intent, random);
        assertThat(random.exhausted()).as("every scripted draw is drawn").isTrue();
    }

    private static Intent strike(String source, String target) {
        return Intent.of(source, Strike.specFor(target), FOE);
    }

    private static List<String> attackers(Store store) {
        return store.log().stream().filter(EffectEntry.class::isInstance).map(EffectEntry.class::cast)
                .filter(entry -> entry.loggedEffect().type().equals("melee-attack"))
                .map(entry -> entry.loggedEffect().params().path("source").asString()).toList();
    }

    private static Creature state(Store store, String id) {
        return (Creature) store.state(id);
    }

    @Test
    void twoAmuletsAnswerEachOtherOnceEachAndItEnds() {
        Store store = wearing(room(), ONE, goblin(5.0), "swing-back");
        wearing(store, TWO, goblin(5.6), "swing-back");
        advance(store, strike(ONE, TWO), HIT, MEAN, HIT, MEAN, HIT, MEAN);
        assertThat(attackers(store)).containsExactly(ONE, TWO, ONE);
        assertThat(state(store, ONE).left(Uses.Use.SWING_BACK, store.area().time())).isZero();
        assertThat(state(store, TWO).left(Uses.Use.SWING_BACK, store.area().time())).isZero();
    }

    @Test
    void theKillOfASwingBackIsTheWearers() {
        Store store = room().put(ONE, goblin(5.0).withHp(0.01));
        wearing(store, TWO, goblin(5.6), "swing-back");
        advance(store, strike(ONE, TWO), HIT, MEAN, HIT, MEAN);
        assertThat(store.has(ONE)).isFalse();
        assertThat(state(store, TWO).kills()).isEqualTo(1);
    }

    @Test
    void everyoneACleaveHitsAnswersForItself() {
        Characters characters = Characters.standard();
        Creature made = (Creature) characters.make(characters.defaultChoice(), "hero", new SplittableRandom(7)).player()
                .withPosition(new Position(5.0, 4.0)).withController(USER);
        Creature hero = (Creature) made.withBloodColor(null).withWielding(null).withWornProtection(null)
                .withWearing(List.of()).withMaxHp(100.0).withHp(100.0);
        Store store = wearing(room(), ONE, hero, "cleaving");
        wearing(store, TWO, goblin(5.6), "swing-back");
        wearing(store, THREE, goblin(4.4), "swing-back");
        advance(store, Intent.of(ONE, Strike.specFor(TWO), USER), HIT, HIT, MEAN, HIT, MEAN, MEAN, HIT, MEAN);
        assertThat(attackers(store)).containsExactly(TWO, THREE);
    }

    @Test
    void swingingBackDoesNotInterruptTheActionTheWearerTookUp() {
        Creature wearer = (Creature) goblin(5.6).withController(null)
                .withBehaviour(Room.rat(Room.repeatWait(60.0)).behaviour());
        Store store = wearing(room(), ONE, wearer, "swing-back");
        store.put(TWO, goblin(5.0));
        advance(store, Intent.of(TWO, Room.waitFor(1.0), FOE));
        assertThat(state(store, ONE).actionInProgress()).as("waiting when it is struck").isNotNull();
        advance(store, strike(TWO, ONE), HIT, MEAN, HIT, MEAN);
        assertThat(attackers(store)).containsExactly(TWO, ONE);
        long retort = store.log().stream().filter(EffectEntry.class::isInstance).map(EffectEntry.class::cast)
                .filter(entry -> ONE.equals(entry.loggedEffect().params().path("source").asString("")))
                .findFirst().orElseThrow().seq();
        assertThat(store.log()).filteredOn(entry -> entry instanceof ActionInterruptedEntry
                && ONE.equals(entry.resource())).as("by the blow alone").isNotEmpty()
                .allMatch(entry -> entry.seq() < retort);
        assertThat(state(store, ONE).actionInProgress()).as("the wait it took up after the blow").isNotNull();
    }

    @Test
    void aThrowDoesNotSetItOff() {
        Store store = wearing(room(), TWO, goblin(5.6), "swing-back");
        store.put(ONE, goblin(5.0)).putItem(ONE, Room.PEBBLES, WorldJson.MODEL.fromJson(Room.object("""
                {"resourceKind":"item","prototype":"pebble","name":"pebble","measure":"count","count":5.0,
                 "mass":150.0}"""), Item.class));
        // The second uniform is whether the pebble breaks.
        store.advance(Intent.of(ONE, Throw.specFor(Room.PEBBLES, TWO), FOE),
                new ScriptedRandom().normal(HIT, MEAN).uniform(0.9, 0.99));
        assertThat(state(store, TWO).hp()).isLessThan(100.0);
        assertThat(state(store, TWO).left(Uses.Use.SWING_BACK, store.area().time())).isEqualTo(1.0);
        assertThat(attackers(store)).isEmpty();
    }
}
