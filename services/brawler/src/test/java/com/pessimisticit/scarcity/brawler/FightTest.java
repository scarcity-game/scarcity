package com.pessimisticit.scarcity.brawler;

import static com.pessimisticit.scarcity.brawler.ChoicesTest.AREA;
import static com.pessimisticit.scarcity.brawler.ChoicesTest.DOG;
import static com.pessimisticit.scarcity.brawler.ChoicesTest.HERO;
import static com.pessimisticit.scarcity.brawler.ChoicesTest.KIN;
import static com.pessimisticit.scarcity.brawler.ChoicesTest.SELF;
import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.combat.Throw;
import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.TurnFrame;
import com.pessimisticit.scarcity.hunting.Behaviour;
import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Equipment;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Timing;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Draught;
import com.pessimisticit.scarcity.world.model.rules.DrinkAction;
import com.pessimisticit.scarcity.world.model.rules.EquipAction;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** What a brawler weighs in a fight, with a hero who strikes back as a goblin does. */
class FightTest {

    private static final String FIRST = "item:00000000-0000-4000-8000-000000000031";
    private static final String SECOND = "item:00000000-0000-4000-8000-000000000032";

    private final Behaviour fight = ChoicesTest.behaviours().fight();

    private static Item item(String prototype, String id) {
        return ItemPrototypes.standard().get(prototype).withId(id).withVersion(1);
    }

    private static Entity hero(double x) {
        return ChoicesTest.hero(x, 0.0).withHp(20.0).withMaxHp(20.0).withSpeed(1.0)
                .withAttributes(new Attributes(1.0, 4.0, 4.0, 4.0));
    }

    /** A goblin at the origin, dressed in what it has equipped. */
    private static Creature goblin(List<Item> items) {
        return new Equipment((Creature) ChoicesTest.goblin(SELF, 0.0, 0.0), items).refreshed(0.0);
    }

    private static Situation turn(Creature self, List<Item> items, Entity... others) {
        Map<String, Entity> entities = new LinkedHashMap<>();
        entities.put(self.id(), self);
        for (Entity other : others) {
            entities.put(other.id(), other);
        }
        return new Situation(new TurnFrame(AREA, SELF, 1, 0.0), self,
                AreaView.of(AREA, new Area(AREA, 0.0), entities).holding(self, items), Factions.standard());
    }

    /** What it considers, by action name. */
    private static Map<String, Plan> weighed(Behaviour fight, Situation turn) {
        return fight.options(turn).plans().stream()
                .collect(Collectors.toMap(plan -> plan.actionSpec().type(), plan -> plan));
    }

    private Map<String, Plan> plans(List<Item> items, Entity... others) {
        return weighed(fight, turn(goblin(items), items, others));
    }

    @Test
    void badlyHurtItDrinksAPotionOfHealing() {
        List<Item> items = List.of(item("potion-of-healing", FIRST));
        Creature hurt = (Creature) goblin(items).withHp(2.0);
        Map<String, Plan> plans = weighed(fight, turn(hurt, items, hero(0.6)));
        assertThat(plans).containsOnlyKeys(DrinkAction.NAME);
        assertThat(plans.get(DrinkAction.NAME).actionSpec()).isEqualTo(DrinkAction.specFor(FIRST));
        assertThat(plans(items, hero(0.6))).as("unhurt").containsOnlyKeys(Strike.NAME);
        assertThat(weighed(fight, turn(hurt, List.of(), hero(0.6)))).as("with none left").containsOnlyKeys(Strike.NAME);
    }

    @Test
    void itDrinksAFightingPotionOnceAndNoneThatIsNoHelpInAFight() {
        List<Item> rage = List.of(item("potion-of-berserk-rage", FIRST));
        assertThat(plans(rage, hero(4.0))).containsOnlyKeys(DrinkAction.NAME);
        Draught.Lasts draught = (Draught.Lasts) ((Potion) rage.getFirst()).draught();
        Creature raging = goblin(rage).withEffect(draught.effectTemplate().on(8.0, 0.0), 0.0);
        assertThat(weighed(fight, turn(raging, rage, hero(4.0)))).containsOnlyKeys("step");
        List<Item> others = List.of(item("potion-of-stealth", FIRST), item("potion-of-experience", SECOND));
        assertThat(plans(others, hero(4.0))).containsOnlyKeys("step");
    }

    @Test
    void itEquipsABetterWeaponItCarriesOnceAndNeverChangesBack() {
        Item knife = item("knife", FIRST).withEquipped(true);
        Item dagger = item("dagger", SECOND);
        Entity tough = hero(4.0).withHp(60.0).withMaxHp(60.0);
        Map<String, Plan> plans = plans(List.of(knife, dagger), tough);
        assertThat(plans).as("nor does it throw it").containsOnlyKeys(EquipAction.NAME, "step");
        assertThat(plans.get(EquipAction.NAME).actionSpec()).isEqualTo(EquipAction.specFor(SECOND));
        assertThat(plans(List.of(knife.withEquipped(false), dagger.withEquipped(true)), tough))
                .doesNotContainKey(EquipAction.NAME);
    }

    @Test
    void underBlowsItChangesItsWeaponOnlyWhenItHasTheTime() {
        List<Item> items = List.of(item("knife", FIRST).withEquipped(true), item("dagger", SECOND));
        Entity tough = hero(0.6).withHp(60.0).withMaxHp(60.0);
        assertThat(plans(items, tough)).as("the next blow would interrupt it").doesNotContainKey(EquipAction.NAME);
        ActionSpec strike = Strike.specFor(SELF);
        assertThat(plans(items, tough.withAction(new ActionInProgress(strike.type(), strike.params(), 0.0, 1.5,
                Timing.START, null)))).as("it is busy for longer").containsKey(EquipAction.NAME);
        assertThat(plans(items, tough.withAction(new ActionInProgress(strike.type(), strike.params(), 0.0, 0.9,
                Timing.START, null)))).doesNotContainKey(EquipAction.NAME);
    }

    @Test
    void itPutsOnArmourItCarriesAgainstOneThatStrikesBack() {
        List<Item> items = List.of(item("leather-armour", FIRST));
        Entity hardy = hero(4.0).withMaxHp(40.0).withHp(40.0);
        assertThat(plans(items, hardy)).as("a fight long enough").containsKey(EquipAction.NAME);
        assertThat(plans(items, ChoicesTest.hero(4.0, 0.0))).as("one that can't").containsOnlyKeys("step");
    }

    @Test
    void itThrowsWhatItCarriesAtOneFarOffButNotWhatItWields() {
        assertThat(plans(List.of(item("dart", FIRST)), hero(6.0)).get(Throw.NAME).actionSpec())
                .isEqualTo(Throw.specFor(FIRST, HERO));
        assertThat(plans(List.of(item("dagger", FIRST).withEquipped(true)), hero(6.0))).containsOnlyKeys("step");
    }

    @Test
    void itDoesNotThrowWithAFriendFirstOnTheLine() {
        List<Item> darts = List.of(item("dart", FIRST));
        Entity friend = ChoicesTest.goblin(KIN, 3.0, 0.0);
        assertThat(plans(darts, hero(6.0), friend)).doesNotContainKey(Throw.NAME);
        assertThat(plans(darts, hero(6.0), friend.withPosition(new Position(3.0, 1.0)))).containsKey(Throw.NAME);
        assertThat(plans(darts, hero(6.0), ChoicesTest.dog(DOG, 3.0, 0.0).withFaction("goblin")))
                .as("another on its side").doesNotContainKey(Throw.NAME);
    }

    @Test
    void itRunsOutOfDartsAndThenWalks() {
        List<Item> held = new ArrayList<>(List.of(
                item("dart", FIRST).combine(item("dart", SECOND))));
        for (int thrown = 0; thrown < 2; thrown++) {
            assertThat(plans(held, hero(7.0))).containsKey(Throw.NAME);
            held = new ArrayList<>(held.getFirst().withoutSingle().stream().toList());
        }
        assertThat(plans(held, hero(7.0))).containsOnlyKeys("step");
    }

    /** A hill giant at the origin with these {@code items}, and what it weighs. */
    private Map<String, Plan> giantsPlans(List<Item> items, Entity... others) {
        Creature giant = (Creature) Prototypes.standard().get("hill-giant").withPosition(new Position(0.0, 0.0))
                .withId(SELF).withVersion(1);
        return weighed(fight, turn(giant, items, others));
    }

    @Test
    void aGiantThrowsItsRocksAtOneFarOffAndStrikesOneBesideIt() {
        List<Item> rocks = List.of(item("rock", FIRST));
        assertThat(giantsPlans(rocks, hero(7.5))).as("there is a way").containsOnlyKeys(Throw.NAME);
        assertThat(giantsPlans(rocks, hero(1.5))).containsOnlyKeys(Strike.NAME);
        assertThat(giantsPlans(rocks, hero(7.5), ChoicesTest.goblin(KIN, 4.0, 0.0).withFaction("giant")))
                .as("over a friend").containsOnlyKeys("step");
        assertThat(giantsPlans(List.of(), hero(7.5))).as("with none left").containsOnlyKeys("step");
    }

    @Test
    void whatIsSwitchedOffIsNotWeighed() {
        Behaviour walking = ChoicesTest.behaviours("controller.weights.throw=0").fight();
        List<Item> darts = List.of(item("dart", FIRST));
        assertThat(weighed(walking, turn(goblin(darts), darts, hero(6.0)))).containsOnlyKeys("step");
    }
}
