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
import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Npc;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.Bleed;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import com.pessimisticit.scarcity.world.model.rules.MessageType;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** A strike end to end through the engine: reach, the hit and damage draws in the log, and a kill. */
class StrikeTest {

    private static final String AREA = "area:00000000-0000-4000-8000-000000000001";
    private static final String STRIKER = "entity:00000000-0000-4000-8000-000000000002";
    private static final String TARGET = "entity:00000000-0000-4000-8000-000000000003";
    private static final String ONLOOKER = "entity:00000000-0000-4000-8000-000000000004";
    private static final Controller BRAWLER = new Controller.Service("brawler");
    private static final Catalogue CATALOGUE = Combat.standard();

    /** A striker of radius 0.3 at the origin: strength 4, dexterity 1. */
    private static Entity striker() {
        return Prototypes.get("mouse").withName("goblin").withRadius(0.3).withPosition(new Position(0.0, 0.0))
                .withAttributes(new Attributes(2.0, 4.0, 1.0, 1.0)).withActions(List.of("strike", "wait"))
                .withController(BRAWLER).withId(STRIKER).withVersion(1);
    }

    /** A target of radius 0.2 with its centre at {@code x} on the x axis: dexterity 1, {@code hp}, no blood. */
    private static Entity target(double x, double hp) {
        return ((Creature) bleeding(x, hp)).withBloodColor(null);
    }

    /** {@link #target} with the mouse's red blood. */
    private static Entity bleeding(double x, double hp) {
        return Prototypes.get("mouse").withName("dog").withRadius(0.2).withPosition(new Position(x, 0.0))
                .withAttributes(new Attributes(1.5, 1.0, 1.0, 1.0)).withHp(hp).withId(TARGET).withVersion(1);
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
        return Engine.advance(AreaSnapshot.of(area(), List.of(striker, target, onlooker())),
                Intent.of(STRIKER, Strike.specFor(TARGET), BRAWLER), rng, 1, CATALOGUE);
    }

    private static Optional<EffectEntry> effect(AdvanceResult result, String type) {
        return result.log().stream().filter(EffectEntry.class::isInstance).map(EffectEntry.class::cast)
                .filter(entry -> entry.loggedEffect().type().equals(type)).findFirst();
    }

    private static ActionStartEntry strikeStart(AdvanceResult result) {
        return result.log().stream().filter(ActionStartEntry.class::isInstance).map(ActionStartEntry.class::cast)
                .filter(entry -> STRIKER.equals(entry.resource()) && entry.actionInProgress().type().equals(Strike.NAME))
                .findFirst().orElseThrow();
    }

    @Test
    void reachIsMeasuredEdgeToEdge() {
        // Centres 0.8 apart, edges 0.8 - 0.3 - 0.2 = 0.3 apart: just within the striker's reach, its radius.
        AdvanceResult within = strike(striker(), target(0.8, 10.0), new ScriptedRandom().normal(-3.0));
        assertThat(effect(within, "melee-attack")).isPresent();
        // Edges 0.31 apart: beyond reach, though the centres are close enough for centre-to-centre reach 0.8.
        assertThatThrownBy(() -> strike(striker(), target(0.81, 10.0), new ScriptedRandom()))
                .isInstanceOf(IntentRejected.class).hasMessageContaining("beyond reach 0.3");
        // A prototype's reach overrides the radius.
        AdvanceResult longer = strike(striker().withReach(1.0), target(1.5, 10.0), new ScriptedRandom().normal(-3.0));
        assertThat(effect(longer, "melee-attack")).isPresent();
    }

    @Test
    void aStrikeAtNothingOrItselfDoesNotStart() {
        assertThatThrownBy(() -> {
            Engine.advance(AreaSnapshot.of(area(), List.of(striker(), onlooker())), Intent.of(STRIKER, Strike.specFor(STRIKER), BRAWLER),
                    new ScriptedRandom(), 1, CATALOGUE);
        }).isInstanceOf(IntentRejected.class).hasMessageContaining("itself");
        assertThatThrownBy(() -> strike(striker(), target(0.5, 10.0).withId(
                "entity:00000000-0000-4000-8000-000000000009"), new ScriptedRandom()))
                .isInstanceOf(IntentRejected.class).hasMessageContaining("no entity");
    }

    /** Both have dexterity 1; the target's radius 0.2 makes it √1.25 harder to hit; it wears nothing and can move. */
    private static final MeleeAttack.Accuracy ACCURACY = new MeleeAttack.Accuracy(1.0, 1 + Math.log1p(0.2),
            1 + Math.log1p(0.2));
    private static final MeleeAttack.Evasion EVASION = new MeleeAttack.Evasion(Math.sqrt(1.25), 1 + Math.log1p(0.2),
            1.0, 1.0, Math.sqrt(1.25) * (1 + Math.log1p(0.2)));
    /** ln(accuracy / evasion): about -0.112, so a hit needs the draw a little above its mean. */
    private static final double HIT_MEAN = Math.log(ACCURACY.value() / EVASION.value());

    @Test
    void aHitDrawsDamageAroundStrengthAndLogsBothDraws() {
        // hit: -0.112 + 0.7 * 0.5 = 0.238 > 0; damage: 4.0 + 0.4 * 1.0 = 4.4
        AdvanceResult result = strike(striker(), target(0.5, 10.0), new ScriptedRandom().normal(0.5, 1.0));
        EffectEntry attack = effect(result, "melee-attack").orElseThrow();
        assertThat(attack.draws()).containsExactly(new LoggedDraw("hit",
                new Draw.Gaussian(HIT_MEAN, MeleeAttack.HIT_SD, null, HIT_MEAN + MeleeAttack.HIT_SD * 0.5)));
        assertThat(attack.result()).isEqualTo(WorldJson.toTree(new MeleeAttack.Result(ACCURACY, EVASION, true)));
        EffectEntry damage = effect(result, "damage").orElseThrow();
        assertThat(damage.cause()).isEqualTo(attack.seq());
        assertThat(damage.draws()).containsExactly(new LoggedDraw("damage",
                new Draw.Gaussian(4.0, 0.4, new Draw.Truncate(0.0, Double.MAX_VALUE), 4.4)));
        assertThat(damage.result().get("hpAfter").asDouble()).isEqualTo(5.6, within(1e-12));
        assertThat(strikeStart(result).actionInProgress().end()).isEqualTo(Strike.DEFAULT_TIME);
    }

    @Test
    void aStrikeIsLevel5BetweenMobsAnd7AtAUsersEntityAndAKillIsADeath() {
        // hit: 0.238 > 0; damage 4.4 of 10 hp, then 4.4 of 3 hp: dead, and the corpse's wait
        AdvanceResult mobs = strike(striker(), target(0.5, 10.0), new ScriptedRandom().normal(0.5, 1.0));
        assertThat(strikeStart(mobs).logTag()).isEqualTo(new LogTag(MessageType.ATTACK, 5));
        assertThat(effect(mobs, "melee-attack").orElseThrow().logTag()).isEqualTo(new LogTag(MessageType.ATTACK, 5));
        assertThat(effect(mobs, "damage").orElseThrow().logTag()).isEqualTo(new LogTag(MessageType.DAMAGE, 5));

        Entity played = target(0.5, 3.0).withController(new Controller.User("user-1"));
        AdvanceResult atUser = strike(striker(), played, new ScriptedRandom().normal(0.5, 1.0, 0.0));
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
                .isEqualTo(WorldJson.toTree(new MeleeAttack.Result(ACCURACY, EVASION, false)));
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
        // The damage draw's z of -50 would be 4.0 - 20 = -16: rejected, and the next, 0.0, is the damage.
        AdvanceResult result = strike(striker(), target(0.5, 10.0), new ScriptedRandom().normal(1.0, -50.0, 0.0));
        EffectEntry damage = effect(result, "damage").orElseThrow();
        assertThat(damage.draws().get(0).draw()).isEqualTo(
                new Draw.Gaussian(4.0, 0.4, new Draw.Truncate(0.0, Double.MAX_VALUE), 4.0));
        assertThat(MeleeAttack.damageRoll(new Attributes(1.0, 0.5, 1.0, 1.0)).min()).isEqualTo(0.0);
    }

    @Test
    void aHitOnACreatureWithBloodBleedsFromTheStriker() {
        // hit, damage 4.4 of 10 hp: 0.44 of it; threshold 0.25 + 0.1 * 3.0 = 0.55, not beaten
        AdvanceResult result = strike(striker(), bleeding(0.5, 10.0), new ScriptedRandom().normal(0.5, 1.0, 3.0));
        EffectEntry bleed = effect(result, "bleed").orElseThrow();
        assertThat(bleed.cause()).isEqualTo(effect(result, "damage").orElseThrow().seq());
        assertThat(bleed.loggedEffect().params().get("from")).isEqualTo(WorldJson.toTree(new Position(0.0, 0.0)));
        assertThat(bleed.result()).isEqualTo(WorldJson.toTree(new Bleed.Clean(0.55)));
    }

    @Test
    void aStrikeThatTakesTheLastHpKillsAndLeavesACorpse() {
        // hit, damage 4.0 of 3 hp, then the corpse's wait: 200 s, the mean
        AdvanceResult result = strike(striker(), target(0.5, 3.0), new ScriptedRandom().normal(1.0, 0.0, 0.0));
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
    void theStrikeTakesThePrototypesStrikeTime() {
        AdvanceResult result = strike(striker().withStrikeTime(0.6), target(0.5, 10.0), new ScriptedRandom().normal(-3.0));
        assertThat(strikeStart(result).actionInProgress().end()).isEqualTo(0.6);
    }
}
