package com.pessimisticit.scarcity.combat.sim;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.rules.Dungeon;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * The report can be made. The committed {@code floors.md} is that of the last rebalancing (README.md, "Rebalancing"),
 * so it may be out of date.
 */
class FloorsReportTest {

    private static final int FLOORS = 17;
    private static final int FIGHTS = 1000;
    private static final int A_FEW = 20;
    private static final Path REPORT = Path.of("floors.md");

    @Test
    void theReportHasARowForEachFloor() throws IOException {
        boolean rebalancing = Boolean.getBoolean("combat.sim.write");
        int fights = rebalancing ? FIGHTS : A_FEW;
        String report = new Floors(Dungeon.standard(), Roster.standard(), FLOORS, fights, Simulation.SEED).markdown();
        assertThat(report).contains("| 0 |", "| 16 |");
        if (rebalancing) {
            Files.writeString(REPORT, report);
        }
    }
}
