package com.pessimisticit.scarcity.world.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pessimisticit.scarcity.world.model.mob.Mobs;
import com.pessimisticit.scarcity.world.model.rules.Kit;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** Weapons: their stats, damage types, and where they come from (docs/resources.md, "Weapons"). */
class WeaponsTest {

    @Test
    void damageTypesAreNonNegativeAndSumToOne() {
        assertThat(new DamageTypes(0.7, 0.3, 0.0).slashing()).isEqualTo(0.7);
        assertThatThrownBy(() -> new DamageTypes(0.7, 0.4, 0.0)).hasMessageContaining("must be 1");
        assertThatThrownBy(() -> new DamageTypes(1.5, -0.5, 0.0)).hasMessageContaining("piercing");
    }

    @Test
    void aWeaponsNumbersArePositive() {
        assertThatThrownBy(() -> new Weapon("swords", 0.0, DamageTypes.SLASHING, 1.0, 0.5, 1.0))
                .hasMessageContaining("damage");
        assertThatThrownBy(() -> new Weapon("swords", 1.0, DamageTypes.SLASHING, 1.0, 0.5, -1.0))
                .hasMessageContaining("strikeTime");
        assertThatThrownBy(() -> new Weapon(" ", 1.0, DamageTypes.SLASHING, 1.0, 0.5, 1.0))
                .hasMessageContaining("skill");
    }

    @Test
    void theWeaponPrototypesHaveWeaponsAndTheBucklerHasNone() {
        assertThat(ItemPrototypes.get("short-sword").weapon().skill()).isEqualTo("swords");
        assertThat(ItemPrototypes.get("dagger").weapon().skill()).isEqualTo("daggers");
        assertThat(ItemPrototypes.get("great-club").weapon().skill()).isEqualTo("clubs");
        assertThat(ItemPrototypes.get("great-club").weapon().damageTypes()).isEqualTo(DamageTypes.BLUDGEONING);
        assertThat(ItemPrototypes.get("buckler").weapon()).isNull();
        assertThat(ItemPrototypes.get("dagger").weapon().strikeTime())
                .isLessThan(ItemPrototypes.get("great-club").weapon().strikeTime());
    }

    @Test
    void anItemsWeaponIsVariedAroundThePrototypesAndAnItemWithNoneIsUnchanged() {
        Item sword = ItemPrototypes.get("short-sword");
        Item varied = sword.varied(new SplittableRandom(7));
        assertThat(varied.weapon()).isNotEqualTo(sword.weapon());
        assertThat(varied.weapon().skill()).isEqualTo("swords");
        assertThat(varied.weapon().damageTypes()).isEqualTo(sword.weapon().damageTypes());
        assertThat(varied.weapon().damage()).isBetween(sword.weapon().damage() * 0.7, sword.weapon().damage() * 1.3);
        Item buckler = ItemPrototypes.get("buckler");
        assertThat(buckler.varied(new SplittableRandom(7))).isSameAs(buckler);
    }

    @Test
    void everyMobSpeciesHasAnUnarmedNaturalWeapon() {
        Mobs.all().forEach((name, species) -> {
            assertThat(species.naturalWeapon()).as(name).isNotNull();
            assertThat(species.naturalWeapon().skill()).as(name).isEqualTo("unarmed");
        });
    }

    @Test
    void aCreaturesWeaponsAreWrittenAndReadBack() {
        Weapon sword = ItemPrototypes.get("short-sword").weapon();
        Creature goblin = ((Creature) Prototypes.get("goblin")).withWielding(new Wielding(sword, 1100.0));
        assertThat(WorldJson.toTree(goblin).get("naturalWeapon").get("skill").asString()).isEqualTo("unarmed");
        Creature read = (Creature) WorldJson.fromJson(WorldJson.toJson(goblin), Entity.class);
        assertThat(read.naturalWeapon()).isEqualTo(goblin.naturalWeapon());
        assertThat(read.wielding()).isEqualTo(new Wielding(sword, 1100.0));
        assertThat(WorldJson.toTree(read.withWielding(null)).has("wielding")).isFalse();
    }

    @Test
    void aKitsWeaponsAreVariedWhenTheCreatureIsMade() {
        Creature skeleton = (Creature) Prototypes.get("skeleton");
        Weapon prototype = ItemPrototypes.get("short-sword").weapon();
        List<Weapon> swords = new ArrayList<>();
        for (long seed = 0; seed < 50; seed++) {
            Kit.draw(new SplittableRandom(seed), skeleton).stream().filter(item -> "short-sword".equals(item.prototype()))
                    .forEach(item -> swords.add(item.weapon()));
        }
        assertThat(swords).isNotEmpty().doesNotContain(prototype).doesNotHaveDuplicates();
    }
}
