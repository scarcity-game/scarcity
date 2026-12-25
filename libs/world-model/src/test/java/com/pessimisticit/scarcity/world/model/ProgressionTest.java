package com.pessimisticit.scarcity.world.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class ProgressionTest {

    @Test
    void theCharacterLevelIsTheFloorAndAtLeastOne() {
        assertThat(Progression.characterLevel(2.6)).isEqualTo(2);
        assertThat(Progression.characterLevel(1.0)).isEqualTo(1);
        assertThat(Progression.characterLevel(0.97)).isEqualTo(1);
    }

    @Test
    void aLevelOneKillOfEqualLevelTakesTenForALevelAndLaterLevelsTakeMore() {
        assertThat(Progression.toNext(1) / Progression.worth(1)).isCloseTo(10.0, within(1e-12));
        assertThat(Progression.toNext(4) / Progression.worth(4)).isCloseTo(20.0, within(1e-9));
        assertThat(Progression.toNext(9) / Progression.worth(9)).isGreaterThan(Progression.toNext(4) / Progression.worth(4));
    }

    @Test
    void theWorthIsTheExactLevelSquared() {
        assertThat(Progression.worth(0.5)).isEqualTo(0.25);
        assertThat(Progression.worth(3.5)).isEqualTo(12.25);
    }

    @Test
    void theWeightIsTheExactLevelCubed() {
        assertThat(Progression.weight(2.5)).isEqualTo(15.625);
        assertThat(Progression.weight(0.5)).isEqualTo(0.125);
        double tenth = Progression.weight(10.0) / (Progression.weight(10.0) + Progression.weight(1.0));
        assertThat(tenth).isCloseTo(0.999, within(1e-3));
    }

    @Test
    void aShareWithinALevelRaisesTheFractionAtThatLevelsRate() {
        assertThat(Progression.advance(1.0, 2.5)).isCloseTo(1.25, within(1e-12));
        assertThat(Progression.advance(2.5, Progression.toNext(2) * 0.25)).isCloseTo(2.75, within(1e-12));
    }

    @Test
    void aBigShareCrossesSeveralLevelsAndCarriesTheRemainderAtTheNewRate() {
        // From 1.5: half of level 1's cost reaches 2.0, all of level 2's reaches 3.0, a quarter of level 3's is left.
        double share = 0.5 * Progression.toNext(1) + Progression.toNext(2) + 0.25 * Progression.toNext(3);
        assertThat(Progression.advance(1.5, share)).isCloseTo(3.25, within(1e-9));
        assertThat(Progression.advance(1.5, 0.0)).isEqualTo(1.5);
    }

    @Test
    void exactlyEnoughLandsOnTheWholeNumber() {
        assertThat(Progression.advance(1.0, Progression.toNext(1))).isEqualTo(2.0);
    }
}
