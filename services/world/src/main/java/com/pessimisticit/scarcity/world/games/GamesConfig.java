package com.pessimisticit.scarcity.world.games;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.WorldBuildProperties;
import com.pessimisticit.scarcity.world.WorldSeedProperties;
import com.pessimisticit.scarcity.world.levels.LevelLog;
import com.pessimisticit.scarcity.world.levels.LevelProperties;
import com.pessimisticit.scarcity.world.model.character.Characters;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import com.pessimisticit.scarcity.world.play.AreaAdvance;
import com.pessimisticit.scarcity.world.seed.Seeder;
import java.util.random.RandomGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.support.TransactionTemplate;

/** The games' side of world: seeding the games at startup (libs/world-seed). */
@Configuration(proxyBeanMethods = false)
public class GamesConfig {

    private static final Logger LOG = LoggerFactory.getLogger(GamesConfig.class);

    /** The races, classes and backgrounds of new characters: the game's content's. */
    @Bean
    Characters characters() {
        return Characters.standard();
    }

    /** What lives on the levels of a dive: the main dungeon's mobs. */
    @Bean
    SpawnTable spawnTable() {
        return SpawnTable.of(SpawnTable.DUNGEON);
    }

    /** What the seeded dive game is made from. */
    @Bean
    Seeder.Recipe seedRecipe(RandomGenerator rng, WorldBuildProperties worldBuildProperties,
            LevelProperties levelProperties, SpawnTable spawnTable) {
        return new Seeder.Recipe(rng, worldBuildProperties.sha(), levelProperties.ranges(), spawnTable);
    }

    @Bean
    Seeder seeder(ResourceStore store, TransactionTemplate tx, Seeder.Recipe recipe, LevelLog levelLog) {
        return new Seeder(store, tx, recipe, levelLog::start);
    }

    /**
     * Seeds the games if they are missing (libs/world-seed), then refreshes the queue of each area it created
     * (the queue is already right; this offers its turn to the outbox). Nothing else is swept at startup (#342).
     * Nothing at all when {@code world.seed.enabled} is false (#581).
     */
    @Bean
    ApplicationRunner seedTestArea(Seeder seeder, AreaAdvance areaAdvance, TransactionTemplate tx,
            WorldSeedProperties worldSeedProperties) {
        return args -> {
            if (!worldSeedProperties.enabled()) {
                LOG.info("seeding is off (world.seed.enabled)");
                return;
            }
            for (String areaId : seeder.seedAreas()) {
                LOG.info("seeded {}", areaId);
                tx.executeWithoutResult(_ -> areaAdvance.refreshQueue(areaId));
            }
        };
    }
}
