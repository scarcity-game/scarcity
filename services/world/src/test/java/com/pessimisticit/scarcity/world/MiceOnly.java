package com.pessimisticit.scarcity.world;

import com.pessimisticit.scarcity.world.model.rules.DungeonBranch;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import java.util.List;
import java.util.Map;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Generated levels with one mouse each, which acts only when a test plays it: these tests are about crossings, turns
 * and the wire. What lives on a floor is libs/world-seed's and libs/codex's to test.
 */
@TestConfiguration(proxyBeanMethods = false)
class MiceOnly {

    static final SpawnTable TABLE = new SpawnTable(new DungeonBranch() {
        @Override
        public String name() {
            return "mice";
        }

        @Override
        public double squareMetresPerMob() {
            return 1e6;
        }

        @Override
        public Map<Rarity, List<String>> mobs() {
            return Map.of(Rarity.COMMON, List.of("mouse"));
        }
    });

    @Bean
    @Primary
    SpawnTable miceOnly() {
        return TABLE;
    }
}
