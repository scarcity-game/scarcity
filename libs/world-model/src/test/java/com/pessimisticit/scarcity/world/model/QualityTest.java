package com.pessimisticit.scarcity.world.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

/** An item prototype behind a quality's name is the plain prototype made with the quality's factors. */
class QualityTest {

    @Test
    void aFineWeaponIsTheCommonOneWithTheFineFactorsAndItsOwnName() {
        Item common = ItemPrototypes.get("longsword");
        Item fine = ItemPrototypes.get("fine-longsword");

        assertThat(fine.prototype()).isEqualTo("fine-longsword");
        assertThat(fine.name()).isEqualTo("fine longsword");
        assertThat(fine.slots()).isEqualTo(common.slots());
        assertThat(fine.weapon().skill()).isEqualTo(common.weapon().skill());
        assertThat(fine.weapon().damage()).isCloseTo(common.weapon().damage() * Quality.FINE.damage(), within(1e-9));
        assertThat(fine.weapon().accuracy()).isCloseTo(common.weapon().accuracy() * Quality.FINE.accuracy(), within(1e-9));
        assertThat(fine.weapon().damageTypes()).isEqualTo(common.weapon().damageTypes());
        assertThat(fine.weapon().reach()).isEqualTo(common.weapon().reach());
        assertThat(fine.weapon().strikeTime()).isEqualTo(common.weapon().strikeTime());
        assertThat(fine.mass()).isCloseTo(common.mass() * Quality.FINE.mass(), within(1e-9));
    }

    @Test
    void crudeArmourProtectsLessAndWeighsMoreWithTheSameCoverage() {
        Item common = ItemPrototypes.get("chain-mail");
        Item crude = ItemPrototypes.get("crude-chain-mail");

        assertThat(crude.armour().protection().slashing())
                .isCloseTo(common.armour().protection().slashing() * Quality.CRUDE.protection(), within(1e-9));
        assertThat(crude.armour().protection().bludgeoning())
                .isCloseTo(common.armour().protection().bludgeoning() * Quality.CRUDE.protection(), within(1e-9));
        assertThat(crude.armour().coverage()).isEqualTo(common.armour().coverage());
        assertThat(crude.mass()).isGreaterThan(common.mass());
    }

    @Test
    void aShieldsEvasionFollowsItsHandling() {
        assertThat(ItemPrototypes.get("masterwork-kite-shield").shield().evasion())
                .isCloseTo(ItemPrototypes.get("kite-shield").shield().evasion() * Quality.MASTERWORK.accuracy(),
                        within(1e-9));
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
    void aQualityOfSomethingThatIsNoWeaponOrArmourOrNoItemIsUnknown() {
        assertThatThrownBy(() -> ItemPrototypes.get("fine-pebble")).hasMessageContaining("pebble");
        assertThatThrownBy(() -> ItemPrototypes.get("fine-nonesuch")).hasMessageContaining("nonesuch");
        assertThatThrownBy(() -> ItemPrototypes.get("fine-fine-dagger")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aQualityItemLooksWornLikeItsPlainPrototype() {
        assertThat(Appearances.worn("masterwork-greatsword")).isEqualTo(Appearances.worn("greatsword")).isPresent();
    }
}
