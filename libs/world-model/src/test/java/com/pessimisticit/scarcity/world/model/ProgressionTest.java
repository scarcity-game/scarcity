package com.pessimisticit.scarcity.world.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class ProgressionTest {

    @Test
    void theCharacterLevelIsTheFloorAndAtLeastOne() {
        assertThat(new Progression(2.6).characterLevel()).isEqualTo(2);
        assertThat(new Progression(1.0).characterLevel()).isEqualTo(1);
        assertThat(new Progression(0.97).characterLevel()).isEqualTo(1);
    }

    @Test
    void aLevelTakesTheSameKillsOfOnesOwnLevelAtAnyHighLevelAndFewerAtALowOne() {
        assertThat(killsToNext(1)).isCloseTo(1.6, within(1e-9));
        assertThat(killsToNext(9)).isBetween(3.4, 3.5);
        assertThat(killsToNext(60)).isBetween(3.9, Progression.KILLS_PER_LEVEL);
    }

    private static double killsToNext(int level) {
        Progression own = new Progression(level);
        return own.toNext() / own.worth(Progression.EQUAL, 1.0);
    }

    @Test
    void theWorthGrowsWithTheExactLevelTheChallengeAndTheSpeed() {
        double usual = new Progression(3.5).worth(0.4, 1.0);
        assertThat(usual).isCloseTo(0.4 * Math.pow(1.3, 3.5), within(1e-12));
        assertThat(new Progression(4.5).worth(0.4, 1.0)).isCloseTo(1.3 * usual, within(1e-12));
        assertThat(new Progression(3.5).worth(0.8, 1.0)).isCloseTo(2 * usual, within(1e-12));
        assertThat(new Progression(3.5).worth(0.4, 2.0)).isCloseTo(1.5 * usual, within(1e-12));
        assertThat(new Progression(3.5).worth(0.4, 0.0)).isCloseTo(0.5 * usual, within(1e-12));
    }

    @Test
    void theWeightIsTheExactLevelCubed() {
        assertThat(new Progression(2.5).weight()).isEqualTo(15.625);
        assertThat(new Progression(0.5).weight()).isEqualTo(0.125);
        double tenth = new Progression(10.0).weight() / (new Progression(10.0).weight() + new Progression(1.0)
                .weight());
        assertThat(tenth).isCloseTo(0.999, within(1e-3));
    }

    @Test
    void aShareWithinALevelRaisesTheFractionAtThatLevelsRate() {
        assertThat(new Progression(1.0).advance(new Progression(1).toNext() * 0.25)).isCloseTo(1.25, within(1e-12));
        assertThat(new Progression(2.5).advance(new Progression(2).toNext() * 0.25)).isCloseTo(2.75, within(1e-12));
    }

    @Test
    void aBigShareCrossesSeveralLevelsAndCarriesTheRemainderAtTheNewRate() {
        // From 1.5: half of level 1's cost reaches 2.0, all of level 2's reaches 3.0, a quarter of level 3's is left.
        double share = 0.5 * new Progression(1).toNext() + new Progression(2).toNext() + 0.25 * new Progression(3)
                .toNext();
        assertThat(new Progression(1.5).advance(share)).isCloseTo(3.25, within(1e-9));
        assertThat(new Progression(1.5).advance(0.0)).isEqualTo(1.5);
    }

    @Test
    void theHighestLevelIsKeptWhateverIsGained() {
        assertThat(new Progression(63.5).advance(1e30)).isEqualTo(64.0);
        assertThat(new Progression(64.0).advance(1e30)).isEqualTo(64.0);
        assertThat(new Progression(63.9).highest()).isFalse();
        assertThat(new Progression(64.0).highest()).isTrue();
    }

    @Test
    void exactlyEnoughLandsOnTheWholeNumber() {
        assertThat(new Progression(1.0).advance(new Progression(1).toNext())).isEqualTo(2.0);
    }
}
