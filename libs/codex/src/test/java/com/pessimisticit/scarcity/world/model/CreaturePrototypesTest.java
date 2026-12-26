package com.pessimisticit.scarcity.world.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The low-level creature of each sprite category: one prototype each, ready to fight. */
class CreaturePrototypesTest {

    /** One per creature category of {@code content/sprites} (the goblin, wild dog and mouse hold three more). */
    static final List<String> NEW = List.of("cave-spider", "giant-wasp", "adder", "giant-newt", "wyrmling", "crow",
            "cave-bat", "wildcat", "wild-boar", "kobold", "young-ogre", "skeleton", "ghost", "imp", "green-slime",
            "floating-eye", "toadstool");

    private static Creature creature(String name) {
        return (Creature) Prototypes.standard().get(name);
    }

    @Test
    void everyCreatureIsAFightingMobOfAStandardFaction() {
        for (String name : NEW) {
            Creature mob = creature(name);
            assertThat(mob.prototype()).isEqualTo(name);
            assertThat(mob.entityKind()).as(name).isEqualTo(EntityKind.MOB);
            boolean thinks = !mob.controller().equals(new Controller.Service("microbe"));
            assertThat(mob.actions()).as(name).startsWith("step", "wait", "strike");
            assertThat(mob.actions().contains("traverse")).as(name + ": only one that thinks takes stairs")
                    .isEqualTo(thinks);
            assertThat(mob.damageable()).as(name).isTrue();
            assertThat(Factions.standard().byName()).as(name).containsKey(mob.faction());
        }
    }

    @Test
    void everyCreatureIsLowLevelWithPlausiblePhysicalValues() {
        for (String name : NEW) {
            Creature mob = creature(name);
            assertThat(mob.hp()).as(name + " hp").isBetween(1.0, 10.0);
            assertThat(mob.attributes().level()).as(name + " level").isBetween(1.0, 3.0);
            assertThat(mob.mass()).as(name + " mass").isPositive();
            assertThat(mob.speed()).as(name + " speed").isBetween(0.1, 3.0);
            assertThat(mob.radius()).as(name + " radius").isBetween(0.05, 0.5);
        }
    }

    @Test
    void theBodylessLeaveNoCorpseAndTheBleedingHaveBlood() {
        for (String name : List.of("skeleton", "ghost", "green-slime", "floating-eye", "toadstool")) {
            assertThat(creature(name).body()).as(name).isNull();
            assertThat(creature(name).bloodColor()).as(name).isEmpty();
        }
        assertThat(creature("imp").bloodColor()).contains(BloodColor.BLACK);
        assertThat(creature("cave-spider").bloodColor()).contains(BloodColor.YELLOW);
        assertThat(creature("cave-spider").body().bones()).isFalse();
        assertThat(creature("adder").body().bones()).isTrue();
    }
}
