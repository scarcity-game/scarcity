package com.pessimisticit.scarcity.world.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.item.Armour;
import com.pessimisticit.scarcity.world.model.item.Weapon;
import com.pessimisticit.scarcity.world.model.mob.Mobs;
import com.pessimisticit.scarcity.world.model.rules.Kit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.node.ObjectNode;

/** Weapons: their stats, damage types, and where they come from (docs/items.md, "Weapons"). */
class WeaponsTest {

    @Test
    void damageTypesAreNonNegativeAndSumToOne() {
        assertThat(new DamageTypes(0.7, 0.3, 0.0).slashing()).isEqualTo(0.7);
        assertThatThrownBy(() -> new DamageTypes(0.7, 0.4, 0.0)).hasMessageContaining("must be 1");
        assertThatThrownBy(() -> new DamageTypes(1.5, -0.5, 0.0)).hasMessageContaining("piercing");
    }

    @Test
    void aWeaponsNumbersArePositive() {
        assertThatThrownBy(() -> new WeaponStats("swords", 0.0, DamageTypes.SLASHING, 1.0, 0.5, 1.0, 0.0, null))
                .hasMessageContaining("damage");
        assertThatThrownBy(() -> new WeaponStats("swords", 1.0, DamageTypes.SLASHING, 1.0, 0.5, -1.0, 0.0, null))
                .hasMessageContaining("strikeTime");
        assertThatThrownBy(() -> new WeaponStats(" ", 1.0, DamageTypes.SLASHING, 1.0, 0.5, 1.0, 0.0, null))
                .hasMessageContaining("skill");
    }

    @Test
    void theWeaponPrototypesHaveWeaponsAndTheBucklerHasNone() {
        assertThat(weapon("short-sword").skill()).isEqualTo("swords");
        assertThat(weapon("dagger").skill()).isEqualTo("daggers");
        assertThat(weapon("great-club").skill()).isEqualTo("clubs");
        assertThat(weapon("great-club").damageTypes()).isEqualTo(DamageTypes.BLUDGEONING);
        assertThat(ItemPrototypes.standard().get("buckler")).isNotInstanceOf(Weapon.class);
        assertThat(weapon("dagger").strikeTime())
                .isLessThan(weapon("great-club").strikeTime());
    }

    @Test
    void anItemsWeaponIsVariedAroundThePrototypesAndAnItemWithNoneIsUnchanged() {
        Weapon sword = (Weapon) ItemPrototypes.standard().get("short-sword");
        Weapon varied = (Weapon) sword.varied(new SplittableRandom(7));
        assertThat(varied.weapon()).isNotEqualTo(sword.weapon());
        assertThat(varied.weapon().skill()).isEqualTo("swords");
        assertThat(varied.weapon().damageTypes()).isEqualTo(sword.weapon().damageTypes());
        assertThat(varied.weapon().damage()).isBetween(sword.weapon().damage() * 0.7, sword.weapon().damage() * 1.3);
        Item collar = ItemPrototypes.standard().get("spiked-collar");
        assertThat(collar.varied(new SplittableRandom(7))).isSameAs(collar);
    }

    @ParameterizedTest
    @CsvSource({"crude, 0.02", ", 0.03", "fine, 0.05", "masterwork, 0.07"})
    void aWeaponIsMadeWithAChanceToCritAboutItsQualitysAndNeverOverATenth(String label, double usual) {
        Quality quality = Stream.of(Quality.values()).filter(each -> each.label().equals(label)).findAny()
                .orElse(null);
        SplittableRandom rng = new SplittableRandom(1484);
        ItemTemplate template = new ItemTemplate("dagger", quality);
        double[] chances = IntStream.range(0, 5_000)
                .mapToDouble(_ -> ((Weapon) template.make(rng)).weapon().procs().get(Weapon.CRIT)).toArray();
        assertThat(DoubleStream.of(chances).average().orElseThrow()).isCloseTo(usual, within(0.02 * usual));
        assertThat(DoubleStream.of(chances).max().orElseThrow()).isLessThanOrEqualTo(Weapon.MOST_CRIT);
        assertThat(DoubleStream.of(chances).min().orElseThrow()).isPositive();
        assertThat(DoubleStream.of(chances).distinct().count()).isGreaterThan(4_000);
    }

    @Test
    void aWeaponMadeBeforeProcsIsReadWithNone() {
        Item made = new ItemTemplate("dagger").make(new SplittableRandom(7))
                .withId("item:00000000-0000-4000-8000-000000000001");
        ObjectNode old = WorldJson.MODEL.toObject(made);
        assertThat(((ObjectNode) old.get("weapon")).remove("procs")).isNotNull();
        Weapon read = (Weapon) WorldJson.MODEL.fromJson(old.toString(), Resource.class);
        assertThat(read.weapon().procs()).isEmpty();
        assertThat(WorldJson.MODEL.toTree(read).get("weapon").has("procs")).isFalse();
    }

    @Test
    void aProcsChanceIsAProbability() {
        assertThatThrownBy(() -> weapon("dagger").withProcs(Map.of("crit", 1.5))).hasMessageContaining("procs.crit");
    }

    @Test
    void anItemsArmourIsVariedAroundThePrototypesAndACoverageStays() {
        Armour armour = (Armour) ItemPrototypes.standard().get("leather-armour");
        Armour varied = (Armour) armour.varied(new SplittableRandom(7));
        assertThat(varied.armour().coverage()).isEqualTo(armour.armour().coverage());
        assertThat(varied.armour().protection()).isNotEqualTo(armour.armour().protection());
        assertThat(varied.armour().protection().bludgeoning())
                .isBetween(armour.armour().protection().bludgeoning() * 0.7,
                        armour.armour().protection().bludgeoning() * 1.3);
    }

    @Test
    void armourAgainstATypeIsNaturalPlusWhatIsWornTimesCoverage() {
        Creature ogre = (Creature) Prototypes.standard().get("young-ogre");
        ArmourStats cap = armour("leather-cap");
        assertThat(ogre.protection(0.0)).isEqualTo(ogre.naturalProtection());
        Creature capped = ogre.withWornProtection(cap.worn());
        assertThat(capped.protection(0.0).slashing())
                .isCloseTo(ogre.naturalProtection().slashing() + cap.protection().slashing() * cap.coverage(),
                        within(1e-12));
        assertThat(((Creature) Prototypes.standard().get("goblin")).protection(0.0)).isEqualTo(Protection.NONE);
        Creature read = (Creature) WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(capped), Entity.class);
        assertThat(read.naturalProtection()).isEqualTo(ogre.naturalProtection());
        assertThat(read.wornProtection()).isEqualTo(cap.worn());
        assertThat(WorldJson.MODEL.toTree(capped).has("naturalProtection")).isTrue();
        assertThat(WorldJson.MODEL.toTree(capped).has("wornProtection")).isTrue();
    }

    @Test
    void everyMobSpeciesHasAnUnarmedNaturalWeapon() {
        Mobs.standard().all().forEach((name, species) -> {
            assertThat(species.naturalWeapon()).as(name).isNotNull();
            assertThat(species.naturalWeapon().skill()).as(name).isEqualTo("unarmed");
        });
    }

    @Test
    void aCreaturesWeaponsAreWrittenAndReadBack() {
        WeaponStats sword = weapon("short-sword");
        Creature goblin = ((Creature) Prototypes.standard().get("goblin")).withWielding(new Wielding(sword, 1100.0));
        assertThat(WorldJson.MODEL.toTree(goblin).get("naturalWeapon").get("skill").asString()).isEqualTo("unarmed");
        Creature read = (Creature) WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(goblin), Entity.class);
        assertThat(read.naturalWeapon()).isEqualTo(goblin.naturalWeapon());
        assertThat(read.wielding()).isEqualTo(new Wielding(sword, 1100.0));
        assertThat(WorldJson.MODEL.toTree(read.withWielding(null)).has("wielding")).isFalse();
    }

    private static WeaponStats weapon(String prototype) {
        return ((Weapon) ItemPrototypes.standard().get(prototype)).weapon();
    }

    private static ArmourStats armour(String prototype) {
        return ((Armour) ItemPrototypes.standard().get(prototype)).armour();
    }

    @Test
    void aKitsWeaponsAreVariedWhenTheCreatureIsMade() {
        Creature skeleton = (Creature) Prototypes.standard().get("skeleton");
        WeaponStats prototype = weapon("short-sword");
        List<WeaponStats> swords = new ArrayList<>();
        for (long seed = 0; seed < 50; seed++) {
            Kit.draw(new SplittableRandom(seed), skeleton).stream()
                    .filter(item -> "short-sword".equals(item.prototype()))
                    .forEach(item -> swords.add(((Weapon) item).weapon()));
        }
        assertThat(swords).isNotEmpty().doesNotContain(prototype).doesNotHaveDuplicates();
    }
}
