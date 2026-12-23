package com.pessimisticit.scarcity.world;

import com.pessimisticit.scarcity.combat.Combat;
import com.pessimisticit.scarcity.resourcemodel.ChangePublisher;
import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.db.AreaLock;
import com.pessimisticit.scarcity.world.db.AreaLogReader;
import com.pessimisticit.scarcity.world.db.AreaLogSeqs;
import com.pessimisticit.scarcity.world.db.AreaRepository;
import com.pessimisticit.scarcity.world.db.GameActivity;
import com.pessimisticit.scarcity.world.db.GameProgress;
import com.pessimisticit.scarcity.world.db.LogSettings;
import com.pessimisticit.scarcity.world.db.TurnOutbox;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/** The world libs shared by every package as beans: the rules catalogue and the database side (world-db). */
@Configuration(proxyBeanMethods = false)
public class WorldConfig {

    /** The standard rules and the fighting rules (libs/combat, #451). */
    @Bean
    Catalogue catalogue() {
        return Combat.standard();
    }

    @Bean
    LogSettings logSettings(@Value("${scarcity.world.log.snapshot-interval-minutes}") long snapshotMinutes,
            @Value("${scarcity.world.log.retention-hours}") long retentionHours) {
        return new LogSettings(Duration.ofMinutes(snapshotMinutes), Duration.ofHours(retentionHours));
    }

    @Bean
    GameActivity gameActivity(JdbcTemplate jdbc) {
        return new GameActivity(jdbc);
    }

    @Bean
    GameProgress gameProgress(JdbcTemplate jdbc) {
        return new GameProgress(jdbc);
    }

    @Bean
    AreaLock areaLock(JdbcTemplate jdbc, LogSettings settings) {
        return new AreaLock(jdbc, settings);
    }

    @Bean
    AreaRepository areaRepository(ResourceStore store, ChangePublisher publisher, JdbcTemplate jdbc,
            LogSettings settings, TurnOutbox turnOutbox) {
        return new AreaRepository(store, publisher, jdbc, settings, turnOutbox);
    }

    /** The log heads for {@code GET …/resources/{id}/versions} (libs/resource-model). */
    @Bean
    AreaLogSeqs areaLogSeqs(JdbcTemplate jdbc) {
        return new AreaLogSeqs(jdbc);
    }

    @Bean
    AreaLogReader areaLogReader(JdbcTemplate jdbc) {
        return new AreaLogReader(jdbc);
    }
}
