package com.pessimisticit.scarcity.world.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import org.junit.jupiter.api.Test;

/** What a creature regains over time (docs/creatures.md, "Regeneration"). */
class RegenerationTest {

    private static Creature hurt(String prototype, double hp, double time) {
        return ((Creature) Prototypes.standard().get(prototype)).struck(hp, time);
    }

    @Test
    void itRegainsHpSlowlyAfterABlowThenAtItsRateAndStopsWhenWhole() {
        Creature goblin = hurt("goblin", 1.0, 0.0);
        double rate = goblin.hpPerSecond();
        assertThat(goblin.asOf(1.0).hp() - 1.0).isBetween(0.1 * rate, 0.15 * rate);
        assertThat(goblin.asOf(200.0).hp() - goblin.asOf(199.0).hp()).isCloseTo(rate, within(1e-3 * rate));
        Creature whole = (Creature) goblin.asOf(10_000.0);
        assertThat(whole.hp()).isEqualTo(whole.maxHp());
        assertThat(whole.healing()).as("nothing left to keep").isNull();
        assertThat(whole.asOf(20_000.0)).isSameAs(whole);
    }

    @Test
    void theRateIsAShareOfMaxHpRaisedByStrengthAndDexterity() {
        Creature goblin = (Creature) Prototypes.standard().get("goblin");
        Attributes own = goblin.attributes();
        Creature stronger = (Creature) goblin.withAttributes(
                new Attributes(own.level(), own.strength() + 5, own.dexterity(), own.intelligence()));
        Creature defter = (Creature) goblin.withAttributes(
                new Attributes(own.level(), own.strength(), own.dexterity() + 5, own.intelligence()));
        assertThat(stronger.hpPerSecond()).isGreaterThan(goblin.hpPerSecond());
        assertThat(defter.hpPerSecond()).isGreaterThan(goblin.hpPerSecond());
        assertThat(((Creature) goblin.withMaxHp(2 * goblin.maxHp())).hpPerSecond()).isEqualTo(2 * goblin.hpPerSecond());
    }

    @Test
    void aTrollIsWholeAgainLongBeforeAnOgre() {
        assertThat(hurt("troll", 1.0, 0.0).asOf(90.0).hp()).isEqualTo(Prototypes.standard().get("troll").maxHp());
        assertThat(hurt("ogre", 1.0, 0.0).asOf(90.0).hp()).isLessThan(0.5 * Prototypes.standard().get("ogre").maxHp());
    }

    @Test
    void aTrollStruckEverySecondStillRegainsHalfItsRate() {
        Creature troll = hurt("troll", 10.0, 0.0);
        double regained = 0;
        for (int second = 1; second <= 10; second++) {
            double healed = troll.asOf(second).hp();
            regained += healed - 10.0;
            troll = troll.struck(10.0, second);
        }
        assertThat(regained).isBetween(5 * troll.hpPerSecond(), 5.5 * troll.hpPerSecond());
    }

    @Test
    void lastingDamageLowersHpAndLeavesTheHealingRunning() {
        Creature struck = (Creature) hurt("goblin", 4.0, 0.0).asOf(100.0);
        Entity poisoned = struck.withHp(struck.hp() - 1.0);
        assertThat(poisoned.asOf(110.0).hp() - poisoned.hp())
                .isCloseTo(struck.asOf(110.0).hp() - struck.hp(), within(1e-12));
        assertThat(struck.struck(struck.hp() - 1.0, 100.0).asOf(110.0).hp()).isLessThan(poisoned.asOf(110.0).hp());
    }

    @Test
    void theDeadAndTheOnesWithNoMaxHpRegainNothing() {
        assertThat(hurt("goblin", 0.0, 0.0).asOf(1000.0).hp()).isZero();
        Entity noMaxHp = Prototypes.standard().get("goblin").withMaxHp(null).withHp(2.0);
        assertThat(noMaxHp.asOf(1000.0).hp()).isEqualTo(2.0);
    }

    @Test
    void oneHurtBeforeHealingWasKeptStartsFromTheFirstTimeItIsAskedFor() {
        Entity stored = Prototypes.standard().get("goblin").withHp(2.0);
        Entity asked = stored.asOf(500.0);
        assertThat(asked.hp()).as("not 500 seconds of it").isEqualTo(2.0);
        assertThat(asked.asOf(510.0).hp()).isGreaterThan(2.0);
    }

    @Test
    void theSecondsUntilWholeAreTheLeastThatMakeItWhole() {
        for (String prototype : List.of("goblin", "troll", "ancient-dragon")) {
            double maxHp = Prototypes.standard().get(prototype).maxHp();
            for (double hp : new double[] {0.01 * maxHp, 0.5 * maxHp, maxHp - 1e-6}) {
                Creature struck = hurt(prototype, hp, 3725.0);
                double seconds = struck.secondsUntilWhole().orElseThrow();
                assertThat(struck.asOf(3725.0 + seconds).hp()).isEqualTo(maxHp);
                assertThat(struck.asOf(3725.0 + 0.999 * seconds).hp()).isLessThan(maxHp);
            }
        }
        assertThat(((Creature) Prototypes.standard().get("goblin")).secondsUntilWhole()).as("whole").isEmpty();
        assertThat(hurt("goblin", 0.0, 0.0).secondsUntilWhole()).as("dead").isEmpty();
    }

    @Test
    void theHealingIsReadBackAsWritten() {
        Entity goblin = hurt("goblin", 3.0, 12.0).withId("entity:00000000-0000-4000-8000-0000000000d1");
        assertThat(((Creature) WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(goblin), Entity.class)).healing())
                .isEqualTo(new Healing(12.0, 0.9));
    }
}
