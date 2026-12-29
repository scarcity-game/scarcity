package com.pessimisticit.scarcity.combat.sim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.offset;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * The report can be made. The committed {@code fights.md} is that of the last rebalancing (README.md, "Rebalancing"),
 * so it may be out of date.
 */
class FightReportTest {

    /** Fights per matchup in the committed report. */
    static final int FIGHTS = 500;
    private static final int A_FEW = 20;
    private static final Path REPORT = Path.of("fights.md");

    @Test
    void theReportHasARowForEachLevel() throws IOException {
        boolean rebalancing = Boolean.getBoolean("combat.sim.write");
        String report = new Simulation(Roster.standard(), rebalancing ? FIGHTS : A_FEW, Simulation.SEED).report();
        assertThat(report).contains("| level 1 |", "| level 10 |");
        if (rebalancing) {
            Files.writeString(REPORT, report);
        }
    }

    @Test
    void probitJudgesTheEdgesTighterThanTheMiddle() {
        assertThat(Probit.ACKLAM.onTarget(410, 1000, 0.5)).isTrue();
        assertThat(Probit.ACKLAM.onTarget(390, 1000, 0.5)).isFalse();
        assertThat(Probit.ACKLAM.onTarget(30, 1000, 0.02)).isTrue();
        assertThat(Probit.ACKLAM.onTarget(60, 1000, 0.02)).isFalse();
        assertThat(Probit.ACKLAM.onTarget(1000, 1000, 1.0)).isTrue();
        assertThat(Probit.ACKLAM.inverse(0.975)).isCloseTo(1.959964, offset(1e-4));
        assertThat(Probit.ACKLAM.inverse(0.01)).isCloseTo(-2.326348, offset(1e-4));
    }

    /** A larger run, by hand: {@code -Dcombat.sim.fights=5000} writes {@code target/fights-5000.md}. */
    @Test
    void aLargerRunOnRequest() throws IOException {
        int fights = Integer.getInteger("combat.sim.fights", 0);
        assumeTrue(fights > 0, "no -Dcombat.sim.fights");
        Path written = Path.of("target", "fights-" + fights + ".md");
        Files.writeString(written, new Simulation(Roster.standard(), fights, Simulation.SEED).report());
        assertThat(written).isNotEmptyFile();
    }
}
