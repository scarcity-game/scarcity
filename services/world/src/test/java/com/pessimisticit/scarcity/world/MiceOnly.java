package com.pessimisticit.scarcity.world;

import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import java.util.List;
import java.util.Map;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Generated levels with one mouse each, which acts only when a test plays it: these tests are about crossings, turns
 * and the wire. What lives on a level is libs/world-seed's and libs/codex's to test.
 */
@TestConfiguration(proxyBeanMethods = false)
class MiceOnly {

    static final SpawnTable TABLE = new SpawnTable(1e6, 1.0, 1.0, 1.0,
            List.of(new SpawnTable.Commonness("common", 1.0, List.of("mouse"))), Map.of(), 1.0, List.of());

    @Bean
    @Primary
    SpawnTable miceOnly() {
        return TABLE;
    }
}
