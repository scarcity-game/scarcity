package com.pessimisticit.scarcity.combat.sim;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * The committed {@code floors.md} is what the spawn table and the rules make: a change to either shows each floor's
 * before and after in the PR's diff (README.md, "Regenerating the report").
 */
class FloorsReportTest {

    private static final int FLOORS = 25;
    private static final int FIGHTS = 1000;
    private static final Path REPORT = Path.of("floors.md");

    @Test
    void theCommittedReportIsCurrent() throws IOException {
        SpawnTable dungeon = SpawnTable.of(SpawnTable.DUNGEON);
        String report = new Floors(dungeon, Roster.standard(), FLOORS, FIGHTS, Simulation.SEED).markdown();
        if (Boolean.getBoolean("combat.sim.write")) {
            Files.writeString(REPORT, report);
        }
        assertThat(Files.readString(REPORT))
                .as("floors.md is stale: regenerate it (libs/combat-sim/README.md)").isEqualTo(report);
    }
}
