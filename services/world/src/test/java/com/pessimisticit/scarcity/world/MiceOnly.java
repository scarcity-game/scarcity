package com.pessimisticit.scarcity.world;

import com.pessimisticit.scarcity.world.model.rules.Dungeon;
import com.pessimisticit.scarcity.world.model.rules.DungeonBranch;
import com.pessimisticit.scarcity.world.model.rules.Find;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import java.util.List;
import java.util.Map;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Generated levels with one mouse each, which acts only when a test plays it, and one find, some pebbles: these tests
 * are about crossings, turns and the wire. What lives on a floor is libs/world-seed's and libs/codex's to test.
 */
@TestConfiguration(proxyBeanMethods = false)
public class MiceOnly {

    static final SpawnTable TABLE = new SpawnTable(new Mice("mice"));

    /** A wing of theirs, which no entrance leads to by itself. */
    public static final String WING = "burrow";

    private record Mice(String name) implements DungeonBranch {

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
            return Map.of(Rarity.COMMON, List.of(new Find("pebble", 1.0, 5)));
        }
    }

    @Bean
    @Primary
    Dungeon miceOnly() {
        return new Dungeon(TABLE, List.of(new SpawnTable(new Mice(WING))), List.of(), List.of());
    }
}
