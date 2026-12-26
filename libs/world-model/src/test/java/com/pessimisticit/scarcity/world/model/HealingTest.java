package com.pessimisticit.scarcity.world.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

/** The clock regeneration runs on: nothing right after a blow, all of it long after, however it is split. */
class HealingTest {

    @Test
    void aBlowHoldsHealingBackAndItComesBack() {
        Healing struck = Healing.struck(100.0, 0.0);
        assertThat(struck.seconds(101.0)).as("a second after a blow").isLessThan(0.05);
        assertThat(struck.seconds(1100.0)).as("long after, short of a full second each only by the fade")
                .isCloseTo(1000.0 - Healing.FADE, within(1e-9));
        assertThat(new Healing(100.0, 0.0).seconds(130.0)).as("unsuppressed").isEqualTo(30.0);
    }

    @Test
    void aBlowNeverHoldsBackTheShareItKeeps() {
        double kept = Healing.struck(100.0, 0.5).seconds(101.0);
        assertThat(kept).isGreaterThan(0.5).isLessThan(0.55);
        assertThat(Healing.struck(100.0, 1.0).seconds(101.0)).as("all of it").isEqualTo(1.0);
    }

    @Test
    void howTheTimeIsSplitDoesNotMatter() {
        Healing struck = Healing.struck(5.0, 0.0);
        double split = struck.seconds(12.0) + struck.asOf(12.0).seconds(47.0)
                + struck.asOf(12.0).asOf(47.0).seconds(90.0);
        assertThat(split).isCloseTo(struck.seconds(90.0), within(1e-9));
    }

    @Test
    void anEarlierTimeChangesNothing() {
        Healing struck = Healing.struck(50.0, 0.0);
        assertThat(struck.seconds(40.0)).isZero();
        assertThat(struck.asOf(40.0)).isEqualTo(struck);
    }
}
