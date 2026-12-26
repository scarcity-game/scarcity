package com.pessimisticit.scarcity.world.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.item.Armour;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import com.pessimisticit.scarcity.world.model.item.Shield;
import com.pessimisticit.scarcity.world.model.item.Weapon;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/** An item made with a quality is its plain prototype with the quality's factors, the quality a field of its own. */
class QualityTest {

    @Test
    void aFineWeaponIsTheCommonOneWithTheFineFactorsAndItsOwnName() {
        Weapon common = (Weapon) ItemPrototypes.standard().get("longsword");
        Weapon fine = (Weapon) common.withQuality(Quality.FINE);

        assertThat(fine.prototype()).isEqualTo("longsword");
        assertThat(fine.quality()).isEqualTo(Quality.FINE);
        assertThat(fine.name()).isEqualTo("fine longsword");
        assertThat(fine.slots()).isEqualTo(common.slots());
        assertThat(fine.weapon().skill()).isEqualTo(common.weapon().skill());
        assertThat(fine.weapon().damage()).isCloseTo(common.weapon().damage() * Quality.FINE.damage(), within(1e-9));
        assertThat(fine.weapon().accuracy())
                .isCloseTo(common.weapon().accuracy() * Quality.FINE.accuracy(), within(1e-9));
        assertThat(fine.weapon().damageTypes()).isEqualTo(common.weapon().damageTypes());
        assertThat(fine.weapon().reach()).isEqualTo(common.weapon().reach());
        assertThat(fine.weapon().strikeTime()).isEqualTo(common.weapon().strikeTime());
        assertThat(fine.mass()).isCloseTo(common.mass() * Quality.FINE.mass(), within(1e-9));
    }

    @Test
    void crudeArmourProtectsLessAndWeighsMoreWithTheSameCoverage() {
        Armour common = (Armour) ItemPrototypes.standard().get("chain-mail");
        Armour crude = (Armour) common.withQuality(Quality.CRUDE);

        assertThat(crude.armour().protection().slashing())
                .isCloseTo(common.armour().protection().slashing() * Quality.CRUDE.protection(), within(1e-9));
        assertThat(crude.armour().protection().bludgeoning())
                .isCloseTo(common.armour().protection().bludgeoning() * Quality.CRUDE.protection(), within(1e-9));
        assertThat(crude.armour().coverage()).isEqualTo(common.armour().coverage());
        assertThat(crude.mass()).isGreaterThan(common.mass());
    }

    @Test
    void aShieldsEvasionFollowsItsHandling() {
        Shield common = (Shield) ItemPrototypes.standard().get("kite-shield");
        Shield masterwork = (Shield) common.withQuality(Quality.MASTERWORK);

        assertThat(masterwork.evasion()).isCloseTo(common.evasion() * Quality.MASTERWORK.accuracy(), within(1e-9));
    }

    @Test
    void theOrderOfQualitiesIsCrudeCommonFineMasterworkOnEveryFactor() {
        assertThat(Quality.CRUDE.damage()).isLessThan(1.0);
        assertThat(Quality.FINE.damage()).isBetween(1.0, Quality.MASTERWORK.damage());
        assertThat(Quality.CRUDE.protection()).isLessThan(1.0);
        assertThat(Quality.FINE.protection()).isBetween(1.0, Quality.MASTERWORK.protection());
        assertThat(Quality.CRUDE.mass()).isGreaterThan(1.0);
        assertThat(Quality.FINE.mass()).isBetween(Quality.MASTERWORK.mass(), 1.0);
    }

    @Test
    void aWearingEntryHasTheQualityWordInFrontOfThePrototype() {
        assertThat(Quality.worn("longsword", Quality.FINE)).isEqualTo("fine-longsword");
        assertThat(Quality.worn("longsword", null)).isEqualTo("longsword");
        assertThat(Quality.ofWorn("masterwork-great-axe")).isEqualTo(Quality.MASTERWORK);
        assertThat(Quality.prototypeOfWorn("masterwork-great-axe")).isEqualTo("great-axe");
        assertThat(Quality.ofWorn("great-axe")).isNull();
        assertThat(Quality.prototypeOfWorn("great-axe")).isEqualTo("great-axe");
        for (String prototype : ItemPrototypes.standard().all().keySet()) {
            assertThat(Quality.ofWorn(prototype)).as("%s doesn't begin with a quality's word", prototype).isNull();
        }
    }

    @Test
    void onlyAPieceWithValuesTakesAQualityAndOnlyOnce() {
        assertThatThrownBy(() -> new ItemTemplate("pebble", Quality.FINE)).hasMessageContaining("pebble");
        assertThatThrownBy(() -> new ItemTemplate("amulet", Quality.FINE)).hasMessageContaining("amulet");
        Equippable fine = ((Equippable) ItemPrototypes.standard().get("dagger")).withQuality(Quality.FINE);
        assertThatThrownBy(() -> fine.withQuality(Quality.FINE)).hasMessageContaining("already");
    }

    @Test
    void aMadeQualityItemKeepsItsQualityOnTheWireAndReadsBackAsItsClass() {
        Item made = new ItemTemplate("greatsword", Quality.MASTERWORK).make(new SplittableRandom(3))
                .withId("item:00000000-0000-4000-8000-000000000001");

        String json = WorldJson.MODEL.toJson(made);
        Resource read = WorldJson.MODEL.fromJson(json, Resource.class);

        assertThat(WorldJson.MODEL.toTree(made).get("quality").asString()).isEqualTo("masterwork");
        assertThat(WorldJson.MODEL.toTree(made).get("prototype").asString()).isEqualTo("greatsword");
        assertThat(read).isInstanceOf(ItemPrototypes.standard().get("greatsword").getClass()).isEqualTo(made);
        assertThat(Appearances.standard().worn(made.prototype())).isPresent();
    }
}
