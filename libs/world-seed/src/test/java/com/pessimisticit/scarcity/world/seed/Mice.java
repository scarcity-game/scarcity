package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.model.rules.DungeonBranch;
import com.pessimisticit.scarcity.world.model.rules.Find;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import java.util.List;
import java.util.Map;

/**
 * A spawn table of mice alone, one to an area whatever its size: for tests of an area rather than of what lives in it.
 */
final class Mice {

    static final SpawnTable TABLE = new SpawnTable(new DungeonBranch() {
        @Override
        public String name() {
            return "mice";
        }

        @Override
        public double mobLevel(int depth) {
            return 1.0;
        }

        @Override
        public double squareMetresPerMob() {
            return 1e6;
        }

        @Override
        public Map<Rarity, List<String>> mobs() {
            return Map.of(Rarity.COMMON, List.of("mouse"));
        }

        @Override
        public double squareMetresPerFind() {
            return 1e6;
        }

        @Override
        public Map<Rarity, List<Find>> finds() {
            return Map.of();
        }
    });

    /** The ways an area of mice may be made, all but the last two: it furnishes no altar or fortress. */
    static final List<String> STRATEGIES = GeneratedAreas.STRATEGIES.subList(0, GeneratedAreas.STRATEGIES.size() - 2);

    /** How likely each of them is. */
    static final List<Double> WEIGHTS = GeneratedAreas.STRATEGY_WEIGHTS.subList(0, STRATEGIES.size());

    private Mice() {
    }
}
