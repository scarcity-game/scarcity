package com.pessimisticit.scarcity.world.model.mob;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Quality;
import com.pessimisticit.scarcity.world.model.item.Weapon;
import com.pessimisticit.scarcity.world.model.rules.Kit;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The creatures and kits of the combat content: how each family and tier relates to the others. */
class CombatContentTest {

    private static Creature creature(String prototype) {
        return (Creature) Prototypes.standard().get(prototype);
    }

    @Test
    void aSpeciesHasTheSkillOfEveryWeaponItsKitCanGiveIt() {
        for (var entry : Kit.standard().entrySet()) {
            Creature mob = creature(entry.getKey());
            for (Kit kit : entry.getValue()) {
                if (!(ItemPrototypes.standard().get(kit.item().prototype()) instanceof Weapon)
                        && ItemPrototypes.standard().get(kit.item().prototype()).throwable()) {
                    assertThat(mob.skills()).as(entry.getKey()).containsKey("throwing");
                }
                if (ItemPrototypes.standard().get(kit.item().prototype()) instanceof Weapon weapon) {
                    assertThat(mob.skills()).as(entry.getKey() + " with " + kit.item().prototype())
                            .containsKey(weapon.weapon().skill());
                }
            }
        }
    }

    @Test
    void everyMobCanBeMadeFromItsPrototypeAndStrikes() {
        for (Species species : Mobs.standard().all().values()) {
            assertThat(species.attributes().level()).as(species.prototype()).isBetween(0.4, 64.0);
            assertThat(species.naturalWeapon()).as(species.prototype()).isNotNull();
            assertThat(species.hp()).as(species.prototype()).isEqualTo(species.maxHp());
        }
    }

    @Test
    void aFamilyRisesInLevelAndHpThroughItsTiers() {
        for (List<String> tiers : List.of(List.of("goblin", "goblin-warrior", "goblin-chief"),
                List.of("orc", "orc-warrior", "orc-chieftain"), List.of("cutthroat", "bandit", "bandit-captain"),
                List.of("young-ogre", "ogre", "ogre-warlord"),
                List.of("skeleton", "skeleton-warrior", "skeleton-knight", "bone-tyrant"),
                List.of("wraith", "dread-wraith"), List.of("wight", "grave-lord"), List.of("troll", "troll-king"),
                List.of("lesser-demon", "greater-demon", "pit-fiend", "demon-lord"),
                List.of("wyrmling", "cave-drake", "fire-drake", "ancient-dragon", "elder-wyrm"))) {
            for (int i = 1; i < tiers.size(); i++) {
                Creature lower = creature(tiers.get(i - 1));
                Creature higher = creature(tiers.get(i));
                assertThat(higher.attributes().level()).as(higher.prototype())
                        .isGreaterThan(lower.attributes().level());
                assertThat(higher.hp()).as(higher.prototype()).isGreaterThan(lower.hp());
            }
        }
    }

    @Test
    void skeletonsResistPiercingAndNotBludgeoningAndZombiesAreSlowAndTough() {
        for (String name : List.of("skeleton", "skeleton-warrior", "skeleton-knight")) {
            var protection = creature(name).naturalProtection();
            assertThat(protection.piercing()).as(name).isGreaterThan(protection.slashing());
            assertThat(protection.bludgeoning()).as(name).isZero();
        }
        assertThat(creature("zombie").speed()).isLessThanOrEqualTo(creature("goblin").speed() / 2);
        assertThat(creature("zombie").hp()).isGreaterThan(creature("goblin").hp());
    }

    @Test
    void theBossesOfEachFamilyAreGearedInQualityGear() {
        for (String name : List.of("goblin-chief", "orc-chieftain", "bandit-captain", "skeleton-knight", "wight",
                "ogre-warlord", "frost-giant", "greater-demon")) {
            assertThat(Kit.of(name)).as(name).anyMatch(kit -> kit.item().quality() == Quality.FINE
                    || kit.item().quality() == Quality.MASTERWORK);
        }
    }
}
