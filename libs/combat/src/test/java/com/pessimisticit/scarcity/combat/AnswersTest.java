package com.pessimisticit.scarcity.combat;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Amount;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Enchantment;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Uses;
import com.pessimisticit.scarcity.world.model.WornEnchantment;
import com.pessimisticit.scarcity.world.model.rules.EffectCall;
import com.pessimisticit.scarcity.world.model.rules.FakeContext;
import com.pessimisticit.scarcity.world.model.rules.ScriptedRandom;
import com.pessimisticit.scarcity.world.model.rules.TestArea;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** What the charges of an amulet do about damage (docs/action-types.md, "Answers to damage"). */
class AnswersTest {

    private static final String WEARER = "entity:00000000-0000-4000-8000-000000000020";
    private static final String STRIKER = "entity:00000000-0000-4000-8000-000000000021";
    private static final String WALL = "entity:00000000-0000-4000-8000-000000000022";
    private static final Position FROM = new Position(8.0, 4.0);
    private static final double NOW = TestArea.ROOM.time();

    private static Creature goblin(double x, double hp) {
        Entity goblin = Prototypes.standard().get("goblin").withPosition(new Position(x, 4.0)).withId(WEARER);
        return (Creature) ((Creature) goblin).withBloodColor(null).withMaxHp(100.0).withHp(hp);
    }

    /** One charge of {@code use}, {@code share} full since {@code at}, back in {@code refill} seconds. */
    private static WornEnchantment charge(Uses.Use use, double refill, double share, double at) {
        Enchantment enchantment = Enchantment.charged("amulet", 1,
                new Enchantment.Charges(use, Amount.flat(1), refill));
        return new WornEnchantment("item:" + use, enchantment, new WornEnchantment.Charge(share, at));
    }

    private static WornEnchantment saveSoul() {
        return charge(Uses.Use.SAVE_SOUL, 600.0, 1.0, NOW);
    }

    private static WornEnchantment swingBack() {
        return charge(Uses.Use.SWING_BACK, 60.0, 1.0, NOW);
    }

    private static WornEnchantment shell() {
        return new WornEnchantment("item:shell", Enchantment.charged("stone-shell", 1,
                new Enchantment.Charges(Uses.Use.ABSORB, Amount.flat(50), 60.0)), new WornEnchantment.Charge(1.0, NOW));
    }

    /** A blow of 8 by {@code striker} (null: no melee blow) at {@code wearer}. */
    private static FakeContext hurt(Creature wearer, String striker, Map<String, Entity> others) {
        Map<String, Entity> entities = new TreeMap<>(others);
        entities.put(WEARER, wearer);
        FakeContext ctx = new FakeContext(TestArea.ROOM, entities, new ScriptedRandom().uniform(0.9).normal(0.0));
        Damage.INSTANCE.run(new Damage.Params(WEARER, FROM, 8.0, 0.5, 0.5, 0.0, 100.0, DamageTypes.BLUDGEONING,
                striker), ctx);
        return ctx;
    }

    private static FakeContext struck(Creature wearer, double strikerAt) {
        return hurt(wearer, STRIKER, Map.of(STRIKER, goblin(strikerAt, 100.0).withId(STRIKER)));
    }

    private static Creature wearer(FakeContext ctx) {
        return (Creature) ctx.entities.get(WEARER);
    }

    private static Damage.Result result(FakeContext ctx) {
        return (Damage.Result) ctx.result;
    }

    @Test
    void saveSoulNegatesADeadlyBlowAndLeavesHpAndShellAsTheyWere() {
        Creature hurt = goblin(5.0, 2.0).withEnchantments(List.of(saveSoul(), shell()));
        Creature wearer = hurt.withEnchantments(List.of(saveSoul(),
                new WornEnchantment("item:shell", shell().enchantment(), new WornEnchantment.Charge(0.02, NOW))));
        FakeContext ctx = struck(wearer, 5.6);
        assertThat(wearer(ctx).hp()).isEqualTo(2.0);
        assertThat(wearer(ctx).left(Uses.Use.ABSORB, NOW)).as("the shell isn't spent").isEqualTo(1.0);
        assertThat(wearer(ctx).left(Uses.Use.SAVE_SOUL, NOW)).isZero();
        assertThat(wearer(ctx).healing()).as("nothing struck it")
                .isEqualTo(((Creature) wearer.asOf(NOW)).healing());
        assertThat(result(ctx).answers()).containsExactly("save-soul");
        assertThat(result(ctx).hpAfter()).isEqualTo(2.0);
        assertThat(ctx.triggered).as("no bleed, no death").isEmpty();
    }

    @Test
    void saveSoulNegatesABlowThatWouldLeaveExactlyNoHp() {
        double taken = result(struck(goblin(5.0, 100.0), 5.6)).taken();
        FakeContext ctx = struck(goblin(5.0, taken).withEnchantments(List.of(saveSoul())), 5.6);
        assertThat(wearer(ctx).hp()).isEqualTo(taken);
        assertThat(result(ctx).answers()).containsExactly("save-soul");
    }

    @Test
    void saveSoulIsKeptThroughABlowThatIsSurvived() {
        FakeContext ctx = struck(goblin(5.0, 50.0).withEnchantments(List.of(saveSoul())), 5.6);
        assertThat(wearer(ctx).hp()).isLessThan(50.0);
        assertThat(wearer(ctx).left(Uses.Use.SAVE_SOUL, NOW)).isEqualTo(1.0);
        assertThat(result(ctx).answers()).isNull();
    }

    @Test
    void saveSoulSavesNobodyUntilItIsFullAgain600sAfter() {
        for (double since : new double[] {599.0, 600.0}) {
            FakeContext ctx = struck(goblin(5.0, 2.0)
                    .withEnchantments(List.of(charge(Uses.Use.SAVE_SOUL, 600.0, 0.0, NOW - since))), 5.6);
            assertThat(wearer(ctx).hp()).as("after " + since).isEqualTo(since < 600.0 ? 0.0 : 2.0);
            assertThat(ctx.triggered).extracting(EffectCall::type)
                    .containsExactlyElementsOf(since < 600.0 ? List.of("die") : List.of());
        }
    }

    @Test
    void swingBackStrikesAStrikerInReach() {
        FakeContext ctx = struck(goblin(5.0, 50.0).withEnchantments(List.of(swingBack())), 5.6);
        assertThat(wearer(ctx).left(Uses.Use.SWING_BACK, NOW)).isZero();
        assertThat(result(ctx).answers()).containsExactly("swing-back");
        assertThat(ctx.triggered).filteredOn(call -> call.type().equals("melee-attack"))
                .extracting(call -> (Object) call.params())
                .containsExactly(new MeleeAttack.Params(WEARER, STRIKER));
    }

    private static void assertKept(FakeContext ctx) {
        assertThat(wearer(ctx).left(Uses.Use.SWING_BACK, NOW)).isEqualTo(1.0);
        assertThat(result(ctx).answers()).isNull();
        assertThat(ctx.triggered).extracting(EffectCall::type).doesNotContain("melee-attack");
    }

    @Test
    void swingBackKeepsItsChargeForAStrikerOutOfReachBehindAWallOrGoneAndAgainstAThrow() {
        Creature wearer = goblin(5.0, 50.0).withEnchantments(List.of(swingBack()));
        assertKept(struck(wearer, 8.0));
        List<Position> corners = new ArrayList<>(List.of(new Position(5.28, 3.0), new Position(5.32, 3.0),
                new Position(5.32, 5.0), new Position(5.28, 5.0)));
        Entity wall = Materials.standard().get("granite").wall(corners).withId(WALL);
        assertKept(hurt(wearer, STRIKER, Map.of(STRIKER, goblin(5.6, 100.0).withId(STRIKER), WALL, wall)));
        assertKept(hurt(wearer, STRIKER, Map.of()));
        assertKept(hurt(wearer, null, Map.of(STRIKER, goblin(5.6, 100.0).withId(STRIKER))));
    }

    @Test
    void swingBackAnswersNeitherADeadlyBlowNorOneTheShellTookWhole() {
        assertKept(struck(goblin(5.0, 2.0).withEnchantments(List.of(swingBack())), 5.6));
        assertKept(struck(goblin(5.0, 50.0).withEnchantments(List.of(swingBack(), shell())), 5.6));
    }
}
