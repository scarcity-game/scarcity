package com.pessimisticit.scarcity.combat.sim;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.mob.Mobs;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * Every species' challenge can be measured. A rebalancing measures them in full and writes them down (README.md,
 * "Rebalancing"); between two of those, what is written may be out of date.
 */
class ChallengeTest {

    private static final int FIGHTS = 1000;
    /** Enough to show that the duel knows all a species can do. */
    private static final int A_FEW = 20;
    private static final Path CODEX = Path.of("../codex/src/main/java");

    @Test
    void everySpeciesChallengeCanBeMeasured() throws IOException {
        boolean rebalancing = Boolean.getBoolean("combat.sim.write");
        Challenge challenge = new Challenge(Roster.standard(), rebalancing ? FIGHTS : A_FEW, Simulation.SEED);
        Map<String, Double> measured = new TreeMap<>(Mobs.standard().all().keySet().parallelStream()
                .collect(Collectors.toMap(name -> name, challenge::of)));
        assertThat(measured.values()).allSatisfy(each -> assertThat(each).isPositive().isFinite());
        if (rebalancing) {
            for (Species species : Mobs.standard().all().values()) {
                write(species, measured.get(species.prototype()));
            }
        }
    }

    /** Puts {@code challenge} in the class file of {@code species}, below its level. */
    private static void write(Species species, double challenge) throws IOException {
        Path file = CODEX.resolve(species.getClass().getName().replace('.', '/') + ".java");
        String source = Files.readString(file).replaceAll("\n *\\.challenge\\([^)]*\\)", "");
        Files.writeString(file, source.replaceFirst("(\n *)(\\.level\\([^)]*\\))", "$1$2$1.challenge(" + challenge
                + ")"));
    }
}
