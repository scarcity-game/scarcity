package com.pessimisticit.scarcity.world.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.combat.Combat;
import com.pessimisticit.scarcity.combat.MeleeAttack;
import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Corpse;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Npc;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.Wielding;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import com.pessimisticit.scarcity.world.model.rules.Bleed;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import com.pessimisticit.scarcity.world.model.rules.MessageType;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** A strike end to end through the engine: reach, the hit and damage draws in the log, and a kill. */
class StrikeTest {

    private static final String AREA = "area:00000000-0000-4000-8000-000000000001";
    private static final String STRIKER = "entity:00000000-0000-4000-8000-000000000002";
    private static final String TARGET = "entity:00000000-0000-4000-8000-000000000003";
    private static final String ONLOOKER = "entity:00000000-0000-4000-8000-000000000004";
    private static final String BETWEEN = "entity:00000000-0000-4000-8000-000000000005";
    private static final Controller BRAWLER = new Controller.Service("brawler");
    private static final Catalogue CATALOGUE = Combat.standard();

    /** Bare hands: damage 2, accuracy 1, reach 0.3 m, a second. */
    private static final WeaponStats FISTS =
            new WeaponStats("unarmed", 2.0, DamageTypes.BLUDGEONING, 1.0, 0.3, 1.0, 0.0, null);
    /** Strength 4 multiplies damage by 1 + ln 2. */
    private static final double MEAN = 2.0 * (1 + Math.log(2.0));
    private static final double SD = MeleeAttack.DAMAGE_SD * MEAN;
    /** Below the mode, strength 4 shortens it. */
    private static final double LEFT = MeleeAttack.DAMAGE_SD / (1 + Math.log(2.0)) * MEAN;

    /** A striker of radius 0.3 at the origin: strength 4, dexterity 1, fists. */
    private static Entity striker() {
        return ((Creature) Prototypes.standard().get("mouse").withName("goblin").withRadius(0.3)
                .withPosition(new Position(0.0, 0.0))
                .withAttributes(new Attributes(2.0, 4.0, 1.0, 1.0))
                .withSkills(Map.of())
                .withActions(List.of("strike", "wait")).withController(BRAWLER).withId(STRIKER).withVersion(1))
                .withNaturalWeapon(FISTS);
    }

    /** {@link #striker} wielding {@code weapon} of {@code grams}. */
    private static Entity wielding(WeaponStats weapon, double grams) {
        return ((Creature) striker()).withWielding(new Wielding(weapon, grams));
    }

    /** A target of radius 0.2 with its centre at {@code x} on the x axis: dexterity 1, {@code hp}, no blood. */
    private static Entity target(double x, double hp) {
        return ((Creature) bleeding(x, hp)).withBloodColor(null);
    }

    /** {@link #target} with the mouse's red blood. */
    private static Entity bleeding(double x, double hp) {
        return Prototypes.standard().get("mouse").withName("dog").withRadius(0.2).withPosition(new Position(x, 0.0))
                .withAttributes(new Attributes(1.5, 1.0, 1.0, 1.0))
                .withSkills(Map.of())
                .withHp(hp)
                .withId(TARGET)
                .withVersion(1);
    }

    /** An idle npc far off: an area with no npc or player in it stands still (docs/actions.md, "Turns"). */
    private static Entity onlooker() {
        return new Npc("onlooker", "onlooker").withPosition(new Position(20.0, 20.0)).withMass(70_000.0).withRadius(0.3)
                .withId(ONLOOKER).withVersion(1);
    }

    private static Area area() {
        return new Area("arena", 0.0, 0, new Turn(STRIKER, BRAWLER, 0.0), List.of()).withId(AREA).withVersion(1);
    }

    private static AdvanceResult strike(Entity striker, Entity target, ScriptedRandom rng) {
        return new Engine(CATALOGUE).advance(AreaSnapshot.of(area(), List.of(striker, target, onlooker())),
                Intent.of(STRIKER, Strike.specFor(TARGET), BRAWLER), rng, 1);
    }

    private static Optional<EffectEntry> effect(AdvanceResult result, String type) {
        return result.log().stream().filter(EffectEntry.class::isInstance).map(EffectEntry.class::cast)
                .filter(entry -> entry.loggedEffect().type().equals(type)).findFirst();
    }

    private static ActionStartEntry strikeStart(AdvanceResult result) {
        return result.log().stream().filter(ActionStartEntry.class::isInstance).map(ActionStartEntry.class::cast)
                .filter(entry -> STRIKER.equals(entry.resource())
                        && entry.actionInProgress().type().equals(Strike.NAME))
                .findFirst().orElseThrow();
    }

    @Test
    void aHurtCreatureRegainsHpOverItsOwnActionWithNoEntryForIt() {
        Creature hurt = ((Creature) striker().withMaxHp(20.0).withHp(20.0)).struck(5.0, 0.0);
        AdvanceResult result = new Engine(CATALOGUE).advance(AreaSnapshot.of(area(), List.of(hurt, onlooker())),
                Intent.of(STRIKER, Room.waitFor(60.0), BRAWLER), new ScriptedRandom(), 1);
        Creature after = (Creature) result.writes().stream().filter(write -> write.id().equals(STRIKER)).findFirst()
                .orElseThrow().resource();
        assertThat(result.area().time()).isEqualTo(60.0);
        assertThat(after.hp()).isEqualTo(5.0 + 60.0 * hurt.hpPerSecond());
        assertThat(after.healing().at()).isEqualTo(60.0);
        assertThat(result.log()).extracting(LogEntry::kind).containsExactly(LogEntry.Kind.INTENT,
                LogEntry.Kind.ACTION_START, LogEntry.Kind.ACTION_END);
    }

    @Test
    void reachIsMeasuredEdgeToEdge() {
        // Centres 0.8 apart, edges 0.8 - 0.3 - 0.2 = 0.3 apart: just within the striker's reach, its weapon's.
        AdvanceResult within = strike(striker(), target(0.8, 10.0), new ScriptedRandom().normal(-3.0));
        assertThat(effect(within, "melee-attack")).isPresent();
        // Edges 0.31 apart: beyond reach, though the centres are close enough for centre-to-centre reach 0.8.
        assertThatThrownBy(() -> strike(striker(), target(0.81, 10.0), new ScriptedRandom()))
                .isInstanceOf(IntentRejected.class).hasMessageContaining("beyond reach 0.3");
        // A weapon with more reach strikes from further.
        WeaponStats pike = new WeaponStats("polearms", 2.0, DamageTypes.PIERCING, 1.0, 1.0, 1.0, 0.0, null);
        AdvanceResult longer = strike(wielding(pike, 2000.0), target(1.5, 10.0), new ScriptedRandom().normal(-3.0));
        assertThat(effect(longer, "melee-attack")).isPresent();
    }

    /** The polygon's wall, with the target 0.8 along the x axis from the striker: just within reach. */
    private static AdvanceResult strikeAcross(Entity between, ScriptedRandom rng) {
        return new Engine(CATALOGUE).advance(AreaSnapshot.of(area(), List.of(striker(), target(0.8, 10.0), onlooker(),
                between)), Intent.of(STRIKER, Strike.specFor(TARGET), BRAWLER), rng, 1);
    }

    private static Entity wall(double minY, double maxY) {
        return Materials.standard().get("granite").wall(List.of(new Position(0.4, minY), new Position(0.5, minY),
                new Position(0.5, maxY), new Position(0.4, maxY))).withId(BETWEEN).withVersion(1);
    }

    @Test
    void aWallOrAStatueOnTheLineBetweenTheCentresStopsAStrike() {
        assertThatThrownBy(() -> strikeAcross(wall(-1.0, 1.0), new ScriptedRandom()))
                .isInstanceOf(IntentRejected.class).hasMessageContaining("is behind " + BETWEEN);
        Entity statue = Prototypes.standard().get("statue").withRadius(0.05).withPosition(new Position(0.45, 0.0))
                .withId(BETWEEN).withVersion(1);
        assertThatThrownBy(() -> strikeAcross(statue, new ScriptedRandom()))
                .isInstanceOf(IntentRejected.class).hasMessageContaining("is behind " + BETWEEN);
    }

    @Test
    void aWallBesideTheLineOrACreatureOnItDoesNotStopAStrike() {
        // The wall's end is within both bodies' width, but not on the line between their centres.
        assertThat(effect(strikeAcross(wall(0.01, 1.0), new ScriptedRandom().normal(-3.0)), "melee-attack"))
                .isPresent();
        Entity creature = Prototypes.standard().get("mouse").withRadius(0.05).withPosition(new Position(0.45, 0.0))
                .withId(BETWEEN).withVersion(1);
        assertThat(effect(strikeAcross(creature, new ScriptedRandom().normal(-3.0)), "melee-attack")).isPresent();
    }

    @Test
    void aStrikeAtNothingOrItselfDoesNotStart() {
        assertThatThrownBy(() -> {
            new Engine(CATALOGUE).advance(AreaSnapshot.of(area(), List.of(striker(), onlooker())), Intent.of(STRIKER,
                    Strike.specFor(STRIKER), BRAWLER), new ScriptedRandom(), 1);
        }).isInstanceOf(IntentRejected.class).hasMessageContaining("itself");
        assertThatThrownBy(() -> strike(striker(), target(0.5, 10.0).withId(
                "entity:00000000-0000-4000-8000-000000000009"), new ScriptedRandom()))
                .isInstanceOf(IntentRejected.class).hasMessageContaining("no entity");
    }

    /**
     * Both have dexterity 1; the target's radius 0.2 makes it 1.25^SIZE_POWER harder to hit; it wears nothing and can
     * move.
     */
    private static final MeleeAttack.Accuracy ACCURACY = new MeleeAttack.Accuracy(1.0, 1 + Math.log1p(0.2), 1.0, 1.0,
            1 + Math.log1p(0.2));
    private static final double SIZE = Math.pow(1.25, MeleeAttack.SIZE_POWER);
    private static final MeleeAttack.Evasion EVASION = new MeleeAttack.Evasion(SIZE, 1 + Math.log1p(0.2),
            1.0, 1.0, 1.0, 1.0, 1.0, 1.0, SIZE * (1 + Math.log1p(0.2)));
    private static final MeleeAttack.Force FORCE = new MeleeAttack.Force(2.0, 1 + Math.log(2.0), 1.0, MEAN,
            MeleeAttack.DAMAGE_SD / (1 + Math.log(2.0)), MeleeAttack.DAMAGE_SD);
    /** ln(accuracy / evasion): about -0.112, so a hit needs the draw a little above its mean. */
    private static final double HIT_MEAN = Math.log(ACCURACY.value() / EVASION.value());

    @Test
    void aHitDrawsDamageAroundTheWeaponTimesStrengthAndLogsBothDraws() {
        // hit: -0.112 + 0.7 * 0.5 = 0.238 > 0; damage: MEAN + SD * 1.0
        AdvanceResult result = strike(striker(), target(0.5, 10.0), new ScriptedRandom().uniform(0.9).normal(0.5, 1.0));
        EffectEntry attack = effect(result, "melee-attack").orElseThrow();
        assertThat(attack.draws()).containsExactly(new LoggedDraw("hit",
                new Draw.Gaussian(HIT_MEAN, MeleeAttack.HIT_SD, null, HIT_MEAN + MeleeAttack.HIT_SD * 0.5)));
        assertThat(attack.result()).isEqualTo(WorldJson.MODEL.toTree(new MeleeAttack.Result(ACCURACY, EVASION, FORCE,
                true, null, null, null)));
        EffectEntry damage = effect(result, "damage").orElseThrow();
        assertThat(damage.cause()).isEqualTo(attack.seq());
        assertThat(damage.draws()).containsExactly(new LoggedDraw("damage",
                new Draw.SplitGaussian(MEAN, LEFT, SD, new Draw.Truncate(0.0, Double.MAX_VALUE), MEAN + SD)));
        assertThat(damage.loggedEffect().params().get("damageTypes"))
                .isEqualTo(WorldJson.MODEL.toTree(DamageTypes.BLUDGEONING));
        assertThat(damage.result().get("hpAfter").asDouble()).isEqualTo(10.0 - MEAN - SD, within(1e-12));
        assertThat(strikeStart(result).actionInProgress().end()).isEqualTo(1.0);
    }

    @Test
    void aStrikeIsLevel5BetweenMobsAnd7AtAUsersEntityAndAKillIsADeath() {
        // hit: 0.238 > 0; damage MEAN + SD of 10 hp, then of 3 hp: dead, and the corpse's wait
        AdvanceResult mobs = strike(striker(), target(0.5, 10.0), new ScriptedRandom().uniform(0.9).normal(0.5, 1.0));
        assertThat(strikeStart(mobs).logTag()).isEqualTo(new LogTag(MessageType.ATTACK, 5));
        assertThat(effect(mobs, "melee-attack").orElseThrow().logTag()).isEqualTo(new LogTag(MessageType.ATTACK, 5));
        assertThat(effect(mobs, "damage").orElseThrow().logTag()).isEqualTo(new LogTag(MessageType.DAMAGE, 5));

        Entity played = target(0.5, 3.0).withController(new Controller.User("user-1"));
        AdvanceResult atUser = strike(striker(), played, new ScriptedRandom().uniform(0.9).normal(0.5, 1.0, 0.0));
        assertThat(strikeStart(atUser).logTag()).isEqualTo(new LogTag(MessageType.ATTACK, 7));
        assertThat(effect(atUser, "melee-attack").orElseThrow().logTag()).isEqualTo(new LogTag(MessageType.ATTACK, 7));
        assertThat(effect(atUser, "damage").orElseThrow().logTag()).isEqualTo(new LogTag(MessageType.DAMAGE, 7));
        assertThat(effect(atUser, "die").orElseThrow().logTag()).isEqualTo(new LogTag(MessageType.DEATH, 9));
    }

    @Test
    void aMissDrawsNoDamage() {
        // hit: -0.112 - 0.7 * 0.5 = -0.462, not above 0
        AdvanceResult result = strike(striker(), target(0.5, 10.0), new ScriptedRandom().normal(-0.5));
        assertThat(effect(result, "melee-attack").orElseThrow().result())
                .isEqualTo(WorldJson.MODEL.toTree(new MeleeAttack.Result(ACCURACY, EVASION, FORCE, false, null,
                        null, null)));
        assertThat(effect(result, "damage")).isEmpty();
        assertThat(((Entity) result.write(TARGET).orElseThrow().resource()).foes()).as("a miss makes a foe too")
                .containsExactly(STRIKER);
    }

    @Test
    void theStrikerJoinsTheTargetsFoesOnce() {
        AdvanceResult result = strike(striker(), target(0.5, 10.0).withFoe(STRIKER), new ScriptedRandom().normal(-0.5));
        assertThat(((Entity) result.write(TARGET).orElseThrow().resource()).foes()).containsExactly(STRIKER);
        assertThat(((Entity) result.write(STRIKER).orElseThrow().resource()).foes()).isEmpty();
    }

    @Test
    void damageIsNeverBelowZero() {
        // The damage draw's z of -50 would be MEAN - 50 SD < 0: rejected, and the next, 0.0, is the damage.
        AdvanceResult result = strike(striker(), target(0.5, 10.0),
                new ScriptedRandom().uniform(0.1, 0.9).normal(0.5, -50.0, 0.0));
        EffectEntry damage = effect(result, "damage").orElseThrow();
        assertThat(damage.draws().get(0).draw()).isEqualTo(
                new Draw.SplitGaussian(MEAN, LEFT, SD, new Draw.Truncate(0.0, Double.MAX_VALUE), MEAN));
    }

    @Test
    void aHitOnACreatureWithBloodBleedsFromTheStriker() {
        // hit, damage MEAN + SD of 10 hp: 0.37 of it; threshold 0.25 + 0.1 * 3.0 = 0.55, not beaten
        AdvanceResult result = strike(striker(), bleeding(0.5, 10.0),
                new ScriptedRandom().uniform(0.9).normal(0.5, 1.0, 3.0));
        EffectEntry bleed = effect(result, "bleed").orElseThrow();
        assertThat(bleed.cause()).isEqualTo(effect(result, "damage").orElseThrow().seq());
        assertThat(bleed.loggedEffect().params().get("from")).isEqualTo(WorldJson.MODEL.toTree(new Position(0.0, 0.0)));
        assertThat(bleed.result()).isEqualTo(WorldJson.MODEL.toTree(new Bleed.Clean(0.55)));
    }

    @Test
    void aStrikeThatTakesTheLastHpKillsAndLeavesACorpse() {
        // hit, damage MEAN of 3 hp, then the corpse's wait: 200 s, the mean
        AdvanceResult result = strike(striker(), target(0.5, 3.0),
                new ScriptedRandom().uniform(0.9).normal(1.0, 0.0, 0.0));
        EffectEntry die = effect(result, "die").orElseThrow();
        assertThat(result.destroyed()).containsExactly(TARGET);
        String corpse = die.result().get("corpse").asString();
        Corpse made = (Corpse) result.write(corpse).orElseThrow().resource();
        assertThat(made.prototype()).isEqualTo(Corpse.FRESH);
        assertThat(made.name()).isEqualTo("dog corpse");
        assertThat(made.of()).isEqualTo("mouse");
        assertThat(made.position()).isEqualTo(new Position(0.5, 0.0));
        assertThat(made.actionInProgress().end()).isEqualTo(200.0);
    }

    @Test
    void theStrikeTakesTheWeaponsStrikeTime() {
        AdvanceResult result = strike(((Creature) striker()).withNaturalWeapon(
                new WeaponStats("unarmed", 2.0, DamageTypes.BLUDGEONING, 1.0, 0.3, 0.6, 0.0, null)), target(0.5, 10.0),
                new ScriptedRandom().normal(-3.0));
        assertThat(strikeStart(result).actionInProgress().end()).isEqualTo(0.6);
    }

    @Test
    void aWieldedWeaponStrikesInsteadOfTheNaturalOneAndItsMassSlowsTheBlow() {
        WeaponStats sword = new WeaponStats("swords", 3.0, new DamageTypes(0.7, 0.3, 0.0), 1.2, 0.6, 1.0, 0.0, null);
        // 3 kg in strength 4 hands: the blow takes 1 + soft(0.75, MASS_K) times as long
        AdvanceResult result = strike(wielding(sword, 3000.0), target(0.9, 10.0),
                new ScriptedRandom().uniform(0.9).normal(0.5, 0.0));
        double slowing = 1 + Math.log1p(0.75 / Strike.MASS_K);
        assertThat(strikeStart(result).actionInProgress().end()).isEqualTo(slowing, within(1e-12));
        EffectEntry attack = effect(result, "melee-attack").orElseThrow();
        assertThat(attack.result().get("accuracy").get("weapon").asDouble()).isEqualTo(1.2);
        EffectEntry damage = effect(result, "damage").orElseThrow();
        assertThat(damage.draws().get(0).draw()).isEqualTo(drawnAtItsMode(3.0 * (1 + Math.log(2.0))));
        assertThat(damage.loggedEffect().params().get("damageTypes"))
                .isEqualTo(WorldJson.MODEL.toTree(sword.damageTypes()));
    }

    @Test
    void anEntityWithNoWeaponStrikesWithAFist() {
        Entity bare = ((Creature) striker()).withNaturalWeapon(null);
        AdvanceResult result = strike(bare, target(0.5, 10.0), new ScriptedRandom().uniform(0.9).normal(0.5, 0.0));
        double mean = 1.0 * (1 + Math.log(2.0));
        assertThat(effect(result, "damage").orElseThrow().draws().get(0).draw()).isEqualTo(drawnAtItsMode(mean));
        assertThat(strikeStart(result).actionInProgress().end()).isEqualTo(1.0);
    }

    /** The damage draw of one of strength 4 about {@code mode}, which came out as that. */
    private static Draw drawnAtItsMode(double mode) {
        return new Draw.SplitGaussian(mode, MeleeAttack.DAMAGE_SD / (1 + Math.log(2.0)) * mode,
                MeleeAttack.DAMAGE_SD * mode, new Draw.Truncate(0.0, Double.MAX_VALUE), mode);
    }

    private static List<String> discovered(AdvanceResult result) {
        return result.log().stream().filter(EffectEntry.class::isInstance).map(EffectEntry.class::cast)
                .filter(entry -> entry.loggedEffect().type().equals("discover-skill"))
                .map(entry -> entry.loggedEffect().params().get("entity").asString()
                        .substring(entry.loggedEffect().params().get("entity").asString().length() - 7) + ":"
                        + entry.loggedEffect().params().get("skill").asString())
                .toList();
    }

    private static Entity written(AdvanceResult result, String id) {
        return (Entity) result.write(id).orElseThrow().resource();
    }

    @Test
    void aStrikeDiscoversTheWeaponsSkillForTheStrikerAndDodgingForTheTargetHitOrMiss() {
        AdvanceResult result = strike(striker(), target(0.5, 10.0), new ScriptedRandom().normal(-3.0));
        assertThat(effect(result, "melee-attack").orElseThrow().result().get("hit").asBoolean()).isFalse();
        assertThat(discovered(result)).containsExactly("0000002:unarmed", "0000003:dodging");
        assertThat(written(result, STRIKER).skills()).containsExactly(Map.entry("unarmed", 0.0));
        assertThat(written(result, TARGET).skills()).containsExactly(Map.entry("dodging", 0.0));
        assertThat(effect(result, "discover-skill").orElseThrow().logTag())
                .isEqualTo(new LogTag(MessageType.SKILL, 4));
    }

    @Test
    void aSkillAlreadyDiscoveredIsNotDiscoveredAgainOrReset() {
        Entity known = striker().withSkills(Map.of("unarmed", 2.0));
        AdvanceResult result = strike(known, target(0.5, 10.0).withSkills(Map.of("dodging", 1.0)),
                new ScriptedRandom().normal(-3.0));
        assertThat(discovered(result)).isEmpty();
        assertThat(result.write(STRIKER).map(write -> ((Entity) write.resource()).skill("unarmed")).orElse(2.0))
                .isEqualTo(2.0);
    }

    @Test
    void aTargetWearingBodyArmourAndHoldingAShieldDiscoversThoseToo() {
        SortedMap<String, List<Item>> held = new TreeMap<>();
        held.put(TARGET, List.of(item("leather-armour", 1), item("buckler", 2)));
        AdvanceResult result = new Engine(CATALOGUE).advance(
                new AreaSnapshot(area(), List.of(striker(), target(0.5, 10.0), onlooker()), held, Map.of()),
                Intent.of(STRIKER, Strike.specFor(TARGET), BRAWLER), new ScriptedRandom().normal(-3.0), 1);
        assertThat(discovered(result)).containsExactly("0000002:unarmed", "0000003:dodging",
                "0000003:armour", "0000003:shields");
    }

    @Test
    void aBodyPieceWithoutAShieldDiscoversNeitherShieldsNorTheShieldOnlyArmour() {
        SortedMap<String, List<Item>> held = new TreeMap<>();
        held.put(TARGET, List.of(item("buckler", 1)));
        AdvanceResult result = new Engine(CATALOGUE).advance(
                new AreaSnapshot(area(), List.of(striker(), target(0.5, 10.0), onlooker()), held, Map.of()),
                Intent.of(STRIKER, Strike.specFor(TARGET), BRAWLER), new ScriptedRandom().normal(-3.0), 1);
        assertThat(discovered(result)).containsExactly("0000002:unarmed", "0000003:dodging",
                "0000003:shields");
    }

    private static Item item(String prototype, int number) {
        return ItemPrototypes.standard().get(prototype).withEquipped(true)
                .<Item>withId("item:00000000-0000-4000-8000-%012d".formatted(100 + number)).withVersion(1);
    }

    private static double factor(double skill) {
        return 1 + Math.log1p(skill / MeleeAttack.SKILL_K);
    }

    @Test
    void theWeaponsSkillRaisesAccuracyAndDamageAndShortensTheBlow() {
        WeaponStats sword = new WeaponStats("swords", 3.0, new DamageTypes(0.7, 0.3, 0.0), 1.2, 0.6, 1.0, 0.0, null);
        Entity skilled = wielding(sword, 1000.0).withSkills(Map.of("swords", 10.0, "unarmed", 99.0));
        AdvanceResult result = strike(skilled, target(0.9, 100.0), new ScriptedRandom().uniform(0.9).normal(-0.3, 0.0));
        double skill = factor(10.0);
        double slowing = 1 + Math.log1p(0.25 / Strike.MASS_K);
        assertThat(strikeStart(result).actionInProgress().end()).isEqualTo(slowing / skill, within(1e-12));
        var accuracy = effect(result, "melee-attack").orElseThrow().result().get("accuracy");
        assertThat(accuracy.get("skill").asDouble()).isEqualTo(skill, within(1e-12));
        assertThat(accuracy.get("value").asDouble())
                .isEqualTo(1.2 * (1 + Math.log1p(0.2)) * skill, within(1e-12));
        double mean = 3.0 * (1 + Math.log(2.0)) * skill;
        assertThat(effect(result, "melee-attack").orElseThrow().result().get("force").get("mode").asDouble())
                .isEqualTo(mean, within(1e-12));
        assertThat(effect(result, "damage").orElseThrow().draws().get(0).draw())
                .isEqualTo(drawnAtItsMode(mean));
    }

    @Test
    void dodgingMultipliesEvasion() {
        AdvanceResult result = strike(striker(), target(0.5, 10.0).withSkills(Map.of("dodging", 5.0)),
                new ScriptedRandom().normal(-3.0));
        var evasion = effect(result, "melee-attack").orElseThrow().result().get("evasion");
        assertThat(evasion.get("dodging").asDouble()).isEqualTo(factor(5.0), within(1e-12));
        assertThat(evasion.get("value").asDouble()).isEqualTo(EVASION.value() * factor(5.0), within(1e-12));
    }

    @Test
    void aShieldAddsItsEvasionGrowingWithTheShieldsSkillAndArmourSkillEasesWhatIsWorn() {
        Item buckler = item("buckler", 1);
        Item armour = item("leather-armour", 2);
        double kilograms = (buckler.mass() + armour.mass()) / 1000.0;
        SortedMap<String, List<Item>> held = new TreeMap<>();
        held.put(TARGET, List.of(buckler, armour));
        Entity trained = target(0.5, 10.0).withSkills(Map.of("shields", 10.0, "armour", 10.0));
        AdvanceResult result = new Engine(CATALOGUE).advance(
                new AreaSnapshot(area(), List.of(striker(), trained, onlooker()), held, Map.of()),
                Intent.of(STRIKER, Strike.specFor(TARGET), BRAWLER), new ScriptedRandom().normal(-3.0), 1);
        var evasion = effect(result, "melee-attack").orElseThrow().result().get("evasion");
        assertThat(evasion.get("shield").asDouble())
                .isEqualTo(1 + ((Equippable) buckler).evasion() * factor(10.0), within(1e-12));
        assertThat(evasion.get("armour").asDouble()).isEqualTo(factor(10.0), within(1e-12));
        // strength 1: the worn kilograms divided by the armour factor
        assertThat(evasion.get("encumbrance").asDouble())
                .isEqualTo(1 + Math.log1p(kilograms / 1.0 / factor(10.0) / MeleeAttack.ENCUMBRANCE_K), within(1e-12));
    }

    @Test
    void aKillIsReportedWithItsKillerWhichCountsIt() {
        // hit z 3, damage z 0: the mean, more than the target's 1 hp; the corpse's wait z 0.
        AdvanceResult result = strike(striker(), target(0.5, 1.0),
                new ScriptedRandom().uniform(0.9).normal(3.0, 0.0, 0.0));
        assertThat(result.deaths()).singleElement().satisfies(death -> {
            assertThat(death.dead().id()).isEqualTo(TARGET);
            assertThat(death.killer().id()).isEqualTo(STRIKER);
            assertThat(death.time()).isZero();
        });
        assertThat(((Creature) result.write(STRIKER).orElseThrow().resource()).kills()).isEqualTo(1);
    }
}
