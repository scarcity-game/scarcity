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

/** Each species' {@code challenge} is what the fights measure (README.md, "Regenerating the report"). */
class ChallengeTest {

    private static final int FIGHTS = 1000;
    private static final Path CODEX = Path.of("../codex/src/main/java");

    @Test
    void everySpeciesChallengeIsWhatItsFightsMeasure() throws IOException {
        Challenge challenge = new Challenge(Roster.standard(), FIGHTS, Simulation.SEED);
        Map<String, Double> measured = new TreeMap<>(Mobs.standard().all().keySet().parallelStream()
                .collect(Collectors.toMap(name -> name, challenge::of)));
        Map<String, Double> written = new TreeMap<>();
        for (Species species : Mobs.standard().all().values()) {
            written.put(species.prototype(), species.challenge());
        }
        if (Boolean.getBoolean("combat.sim.write")) {
            for (Species species : Mobs.standard().all().values()) {
                write(species, measured.get(species.prototype()));
            }
            return;
        }
        assertThat(written).as("stale: regenerate them (libs/combat-sim/README.md)").isEqualTo(measured);
    }

    /** Puts {@code challenge} in the class file of {@code species}, below its level. */
    private static void write(Species species, double challenge) throws IOException {
        Path file = CODEX.resolve(species.getClass().getName().replace('.', '/') + ".java");
        String source = Files.readString(file).replaceAll("\n *\\.challenge\\([^)]*\\)", "");
        Files.writeString(file, source.replaceFirst("(\n *)(\\.level\\([^)]*\\))", "$1$2$1.challenge(" + challenge
                + ")"));
    }
}
