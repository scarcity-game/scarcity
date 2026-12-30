package com.pessimisticit.scarcity.world.model.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.EntityTemplate;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.Stash;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.item.Weapon;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** Carrying and wearing items: {@code pick-up}, {@code drop}, {@code equip}, {@code unequip}, and a death's drop. */
class ItemsTest {

    private static final String GOBLIN = "entity:00000000-0000-4000-8000-0000000000a1";
    private static final String DOG = "entity:00000000-0000-4000-8000-0000000000a2";
    private static final String STASH = "entity:00000000-0000-4000-8000-0000000000a3";
    private static final Catalogue CATALOGUE = Catalogue.standard();
    private static final Settle SETTLE = new Settle(CreateItem.INSTANCE, Stack.INSTANCE);

    private static Item item(String prototype) {
        return new ItemTemplate(prototype).of(1000.0);
    }

    private static ActionSpec spec(String type, String item) {
        return new ActionSpec(type, WorldJson.MODEL.toObject(new ItemAction.Params(item)));
    }

    /** A goblin at (5.6, 4), a wild dog at (2, 2), and a stash at (5, 4). */
    private static FakeContext ctx() {
        return ctx(new ScriptedRandom());
    }

    /** A goblin at (5.6, 4), a wild dog at (2, 2), and a stash at (5, 4); {@code random} draws. */
    private static FakeContext ctx(ScriptedRandom random) {
        Map<String, Entity> entities = new HashMap<>(TestArea.seed());
        entities.put(GOBLIN, handy(new EntityTemplate("goblin").at(new Position(5.6, 4.0))));
        entities.put(DOG, handy(new EntityTemplate("wild-dog").at(new Position(2.0, 2.0))));
        entities.put(STASH, Stash.at(new Position(5.0, 4.0)));
        return new FakeContext(TestArea.ROOM, entities, random);
    }

    private static Actor actor(FakeContext ctx, String id) {
        return new Actor(id, ctx.peek(id), ctx);
    }

    /** {@code creature} able to carry and wear things, as a player is. */
    private static Entity handy(Entity creature) {
        return creature.withActions(List.of("step", "wait", "traverse", "pick-up", "drop", "equip", "unequip"));
    }

    private static void start(FakeContext ctx, String who, String type, String item) {
        CATALOGUE.start(spec(type, item), actor(ctx, who));
    }

    private static void rejected(FakeContext ctx, String who, String type, String item, String message) {
        assertThatThrownBy(() -> start(ctx, who, type, item)).isInstanceOf(InvalidAction.class)
                .hasMessageContaining(message);
    }

    @Test
    void pickingUpTakesTheItemFromAStashInReachIntoTheTaker() {
        FakeContext ctx = ctx();
        String dagger = ctx.createItem(STASH, item("dagger"));
        assertThat(CATALOGUE.start(spec("pick-up", dagger), actor(ctx, GOBLIN)).duration(actor(ctx, GOBLIN)))
                .isEqualTo(PickUp.DURATION);
        List<EffectCall<?>> atEnd = new PickUp(new Take(CreateItem.INSTANCE, Stack.INSTANCE))
                .onEnd(new ItemAction.Params(dagger), actor(ctx, GOBLIN));
        assertThat(atEnd.getFirst().params()).isEqualTo(new Take.Params(dagger, GOBLIN));

        new Take(CreateItem.INSTANCE, Stack.INSTANCE).run(new Take.Params(dagger, GOBLIN), ctx);

        assertThat(ctx.items()).doesNotContainKey(dagger);
        assertThat(ctx.result).isEqualTo(new Take.Result(STASH));
        assertThat(ctx.triggered.getFirst().params()).isEqualTo(new CreateItem.Params(GOBLIN, item("dagger")));
    }

    @Test
    void aTakenItemStacksOntoALikeOneTheTakerCarries() {
        FakeContext ctx = ctx();
        String carried = ctx.createItem(GOBLIN, new ItemTemplate("pebble").of(30.0));
        String lying = ctx.createItem(STASH, new ItemTemplate("pebble").of(31.0));
        new Take(CreateItem.INSTANCE, Stack.INSTANCE).run(new Take.Params(lying, GOBLIN), ctx);
        assertThat(ctx.triggered.getFirst().params())
                .isEqualTo(new Stack.Params(carried, new ItemTemplate("pebble").of(31.0)));
    }

    @Test
    void anItemSomeoneTookFirstIsSkipped() {
        FakeContext ctx = ctx();
        new Take(CreateItem.INSTANCE, Stack.INSTANCE).run(new Take.Params("item:gone", GOBLIN), ctx);
        assertThat(ctx.result).isEqualTo(new Take.Skipped("gone"));
        assertThat(ctx.triggered).isEmpty();
    }

    @Test
    void pickingUpNeedsAStashWithinReach() {
        FakeContext ctx = ctx();
        String dagger = ctx.createItem(STASH, item("dagger"));
        String carried = ctx.createItem(GOBLIN, item("dagger"));
        rejected(ctx, DOG, "pick-up", dagger, "more than the reach of 1.0");
        rejected(ctx, DOG, "pick-up", carried, "is not on the floor");
        rejected(ctx, GOBLIN, "pick-up", "item:00000000-0000-4000-8000-000000000001", "no item");
    }

    @Test
    void aBodyWearsOnlyWhatItHasSlotsFor() {
        FakeContext ctx = ctx();
        String dogDagger = ctx.createItem(DOG, item("dagger"));
        String collar = ctx.createItem(DOG, item("spiked-collar"));
        String pebble = ctx.createItem(GOBLIN, new ItemTemplate("pebble").of(30.0));
        String worn = ctx.createItem(GOBLIN, item("dagger").withEquipped(true));
        String lying = ctx.createItem(STASH, item("buckler"));

        start(ctx, DOG, "equip", collar);
        rejected(ctx, DOG, "equip", dogDagger, "needs hand.main, and its body has neck, barding");
        rejected(ctx, GOBLIN, "equip", pebble, "can't be equipped");
        rejected(ctx, GOBLIN, "equip", worn, "equipped already");
        rejected(ctx, GOBLIN, "equip", lying, "is not carried by it");
        rejected(ctx, GOBLIN, "unequip", ctx.createItem(GOBLIN, item("leather-cap")), "is not equipped");
        rejected(ctx, GOBLIN, "drop", lying, "is not carried by it");
        start(ctx, GOBLIN, "unequip", worn);
        start(ctx, GOBLIN, "drop", worn);
    }

    @Test
    void aTwoHandedWeaponTakesOffWhatIsInEitherHand() {
        FakeContext ctx = ctx();
        String sword = ctx.createItem(GOBLIN, item("short-sword").withEquipped(true));
        String buckler = ctx.createItem(GOBLIN, item("buckler").withEquipped(true));
        String cap = ctx.createItem(GOBLIN, item("leather-cap").withEquipped(true));
        String club = ctx.createItem(GOBLIN, item("great-club"));
        start(ctx, GOBLIN, "equip", club);

        Equip.INSTANCE.run(new HeldItemEffect.Params(club), ctx);

        assertThat(ctx.result)
                .isEqualTo(new Equip.Result(List.of(Slot.HAND_MAIN, Slot.HAND_OFF), List.of(sword, buckler)));
        assertThat(ctx.peekItem(club).equipped()).isTrue();
        assertThat(ctx.peekItem(sword).equipped()).isFalse();
        assertThat(ctx.peekItem(buckler).equipped()).isFalse();
        assertThat(ctx.peekItem(cap).equipped()).isTrue();

        Unequip.INSTANCE.run(new HeldItemEffect.Params(club), ctx);
        assertThat(ctx.peekItem(club).equipped()).isFalse();
        assertThat(ctx.itemsIn(GOBLIN)).containsExactly(sword, buckler, cap, club);
    }

    @Test
    void aDropSettlesTheItemUnequippedAtTheCarriersFeet() {
        FakeContext ctx = ctx();
        String dagger = ctx.createItem(GOBLIN, item("dagger").withEquipped(true));
        new Drop(SETTLE).run(new HeldItemEffect.Params(dagger), ctx);
        assertThat(ctx.itemsIn(GOBLIN)).isEmpty();
        assertThat(ctx.result).isEqualTo(new Drop.Result(GOBLIN));
        assertThat(ctx.triggered.getFirst().params())
                .isEqualTo(new Settle.Params(new Position(5.6, 4.0), item("dagger").withPutDown(true)));
    }

    @Test
    void theDeadDropWhatTheyCarriedBeforeTheyGo() {
        FakeContext ctx = ctx(new ScriptedRandom().normal(0.0));
        ctx.createItem(GOBLIN, item("dagger").withEquipped(true));
        ctx.createItem(GOBLIN, item("leather-cap"));
        new Die(SETTLE, Experience.INSTANCE).run(new Die.Params(GOBLIN), ctx);
        assertThat(ctx.destroyed).containsExactly(GOBLIN);
        assertThat(ctx.items()).isEmpty();
        Species goblin = (Species) Prototypes.standard().get("goblin");
        assertThat(ctx.triggered.stream().map(effect -> (Object) effect.params()).toList()).containsExactly(
                new Settle.Params(new Position(5.6, 4.0), item("dagger")),
                new Settle.Params(new Position(5.6, 4.0), item("leather-cap")),
                new Experience.Params(GOBLIN, "goblin", goblin.attributes().level(), goblin.challenge(),
                        goblin.speed()));
    }

    @Test
    void aMobIsMadeWithItsKitWornWhereItFits() {
        Creature goblin = (Creature) Prototypes.standard().get("goblin");
        // dagger: drawn (u 0.1 < 0.5), mass z 0, then its weapon's four z of 0 and its crit's; leather cap: not (0.9);
        // leather armour: drawn (0.05 < 0.15), z 1, then its protection's three z of 0.
        ScriptedRandom rng = new ScriptedRandom().uniform(0.1, 0.9, 0.05)
                .normal(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0);
        List<Item> gear = Kit.draw(rng, goblin);
        assertThat(gear).extracting(Item::prototype).containsExactly("dagger", "leather-armour");
        assertThat(gear).allMatch(Item::equipped);
        assertThat(gear.get(0).mass()).isEqualTo(450.0);
        assertThat(gear.get(1).mass()).isCloseTo(6825.0, within(1e-9));
        assertThat(((Weapon) gear.get(0)).weapon()).as("z 0: the prototype's, and the usual crit")
                .isEqualTo(((Weapon) ItemPrototypes.standard().get("dagger")).weapon()
                        .withProcs(Map.of(Weapon.CRIT, 0.03)));

        FakeContext ctx = ctx();
        Create.INSTANCE.run(
                new Create.Params(FakeContext.AREA, goblin.withPosition(new Position(3.0, 3.0)), null, gear), ctx);
        assertThat(ctx.itemsIn(ctx.created.getFirst())).extracting(id -> ctx.peekItem(id).prototype())
                .containsExactly("dagger", "leather-armour");
    }

    @Test
    void aPieceOfSeveralIsOneStackAndAFloorsQualitiesKeepItSo() {
        Creature giant = (Creature) Prototypes.standard().get("hill-giant");
        Kit rocks = new Kit(new ItemTemplate("rock"), 1.0, 3);
        Item stack = Kit.draw(new SplittableRandom(1), giant, List.of(rocks)).getFirst();
        assertThat(stack.count()).isEqualTo(3.0);
        assertThat(stack.throwable()).isTrue();
        assertThat(SpawnTable.of(SpawnTable.DUNGEON).kit(new SplittableRandom(1), "hill-giant", 12))
                .extracting(Kit::count).isEqualTo(Kit.of("hill-giant").stream().map(Kit::count).toList());
        assertThatThrownBy(() -> new Kit(new ItemTemplate("rock"), 1.0, 0)).hasMessageContaining("count");
    }

    @Test
    void everyKitPieceFitsItsCreature() {
        Kit.standard().forEach((prototype, kits) -> {
            Creature creature = (Creature) Prototypes.standard().get(prototype);
            for (Kit kit : kits) {
                assertThat(creature.fits(kit.item().of(1.0).slots())).as(prototype + " " + kit.item().prototype())
                        .isTrue();
            }
        });
    }
}
