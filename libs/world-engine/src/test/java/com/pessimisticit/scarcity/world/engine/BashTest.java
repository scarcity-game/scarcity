package com.pessimisticit.scarcity.world.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.combat.Bash;
import com.pessimisticit.scarcity.combat.Combat;
import com.pessimisticit.scarcity.combat.MeleeAttack;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Npc;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** A bash end to end through the engine: offered by the shield worn, its reach, and a blow with the shield. */
class BashTest {

    private static final String AREA = "area:00000000-0000-4000-8000-000000000001";
    private static final String BASHER = "entity:00000000-0000-4000-8000-000000000002";
    private static final String TARGET = "entity:00000000-0000-4000-8000-000000000003";
    private static final String ONLOOKER = "entity:00000000-0000-4000-8000-000000000004";
    private static final String SHIELD = "item:00000000-0000-4000-8000-000000000101";
    private static final Controller BRAWLER = new Controller.Service("brawler");
    private static final Catalogue CATALOGUE = Combat.standard();

    /** A basher of radius 0.3 at the origin, strength 4, that lists only {@code strike} and {@code wait}. */
    private static Creature basher() {
        return (Creature) Prototypes.standard().get("mouse").withName("goblin").withRadius(0.3)
                .withPosition(new Position(0.0, 0.0)).withAttributes(new Attributes(2.0, 4.0, 1.0, 1.0))
                .withSkills(Map.of()).withActions(List.of("strike", "wait")).withController(BRAWLER).withId(BASHER)
                .withVersion(1);
    }

    /** {@link #basher} wearing the buckler, as the engine keeps {@code wearing} for it. */
    private static Creature withBuckler() {
        return basher().withWearing(List.of("buckler"));
    }

    private static Entity target(double x) {
        return ((Creature) Prototypes.standard().get("mouse").withName("dog").withRadius(0.2)
                .withPosition(new Position(x, 0.0))
                .withAttributes(new Attributes(1.5, 1.0, 1.0, 1.0)).withSkills(Map.of()).withHp(50.0).withId(TARGET)
                .withVersion(1)).withBloodColor(null);
    }

    private static Entity onlooker() {
        return new Npc("onlooker", "onlooker").withPosition(new Position(20.0, 20.0)).withMass(70_000.0).withRadius(0.3)
                .withId(ONLOOKER).withVersion(1);
    }

    private static Item buckler() {
        return ItemPrototypes.standard().get("buckler").withEquipped(true).<Item>withId(SHIELD).withVersion(1);
    }

    private static AdvanceResult bash(Entity basher, Entity target, List<Item> carried, ScriptedRandom rng) {
        SortedMap<String, List<Item>> held = new TreeMap<>();
        if (!carried.isEmpty()) {
            held.put(BASHER, carried);
        }
        Area area = new Area("arena", 0.0, 0, new Turn(BASHER, BRAWLER, 0.0), List.of()).withId(AREA).withVersion(1);
        return new Engine(CATALOGUE).advance(
                new AreaSnapshot(area, List.of(basher, target, onlooker()), held, Map.of()),
                Intent.of(BASHER, Bash.specFor(TARGET), BRAWLER), rng, 1);
    }

    private static EffectEntry meleeAttack(AdvanceResult result) {
        return result.log().stream().filter(EffectEntry.class::isInstance).map(EffectEntry.class::cast)
                .filter(entry -> entry.loggedEffect().type().equals(MeleeAttack.NAME)).findFirst().orElseThrow();
    }

    @Test
    void aWornShieldOffersBashBesideTheCreaturesOwnActionsAndTakingItOffTakesThatAway() {
        assertThat(withBuckler().availableActions()).containsExactly("strike", "wait", "bash");
        assertThat(basher().availableActions()).containsExactly("strike", "wait");
        assertThatThrownBy(() -> bash(basher(), target(0.6), List.of(buckler().withEquipped(false)),
                new ScriptedRandom()))
                .isInstanceOf(IntentRejected.class).hasMessageContaining("not in the entity's actions");
    }

    @Test
    void aBashReachesOnlyItsShortReachEdgeToEdge() {
        // Edges 0.6 - 0.3 - 0.2 = 0.1 apart: within 0.2.
        assertThat(meleeAttack(bash(withBuckler(), target(0.6), List.of(buckler()), new ScriptedRandom().normal(-3.0))))
                .isNotNull();
        // Edges 0.25 apart: beyond it, though a fist reaches 0.3.
        assertThatThrownBy(() -> bash(withBuckler(), target(0.75), List.of(buckler()), new ScriptedRandom()))
                .isInstanceOf(IntentRejected.class).hasMessageContaining("beyond reach 0.2");
    }

    @Test
    void aWallBetweenThemStopsABash() {
        Entity wall = Materials.standard().get("granite").wall(List.of(new Position(0.32, -1.0),
                new Position(0.38, -1.0),
                new Position(0.38, 1.0), new Position(0.32, 1.0)))
                .withId("entity:00000000-0000-4000-8000-000000000005").withVersion(1);
        Area area = new Area("arena", 0.0, 0, new Turn(BASHER, BRAWLER, 0.0), List.of()).withId(AREA).withVersion(1);
        AreaSnapshot walled = new AreaSnapshot(area, List.of(withBuckler(), target(0.6), onlooker(), wall),
                new TreeMap<>(Map.of(BASHER, List.of(buckler()))), Map.of());
        assertThatThrownBy(() -> new Engine(CATALOGUE).advance(walled, Intent.of(BASHER, Bash.specFor(TARGET), BRAWLER),
                new ScriptedRandom(), 1))
                .isInstanceOf(IntentRejected.class).hasMessageContaining("is behind " + wall.id());
    }

    @Test
    void aBashIsABludgeoningBlowWithTheShieldItsMassAndTheShieldsSkill() {
        Item buckler = buckler();
        Creature skilled = (Creature) withBuckler().withSkills(Map.of("shields", 9.0));
        AdvanceResult result = bash(skilled, target(0.6), List.of(buckler),
                new ScriptedRandom().uniform(0.9).normal(3.0, 0.0));

        EffectEntry attack = meleeAttack(result);
        assertThat(attack.loggedEffect().params().get("shield").asString()).isEqualTo(SHIELD);
        var force = attack.result().get("force");
        double weapon = Bash.BASE_DAMAGE * (1 + Math.log1p(buckler.mass() / 1000.0 / Bash.MASS_K));
        assertThat(force.get("weapon").asDouble()).isCloseTo(weapon, within(1e-12));
        assertThat(force.get("skill").asDouble()).isCloseTo(1 + Math.log(2.0), within(1e-12));
        assertThat(attack.result().get("accuracy").get("weapon").asDouble()).isEqualTo(Bash.ACCURACY);
        EffectEntry damage = result.log().stream().filter(EffectEntry.class::isInstance).map(EffectEntry.class::cast)
                .filter(entry -> entry.loggedEffect().type().equals("damage")).findFirst().orElseThrow();
        assertThat(damage.loggedEffect().params().get("damageTypes"))
                .isEqualTo(WorldJson.MODEL.toTree(DamageTypes.BLUDGEONING));
        ActionStartEntry start = result.log().stream().filter(ActionStartEntry.class::isInstance)
                .map(ActionStartEntry.class::cast)
                .filter(entry -> entry.actionInProgress().type().equals(Bash.NAME)).findFirst().orElseThrow();
        assertThat(start.actionInProgress().end()).as("the bash time over the shields factor")
                .isCloseTo(Bash.BASH_TIME / (1 + Math.log(2.0)), within(1e-12));
    }
}
