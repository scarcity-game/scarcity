package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.controller.CommonProperties;
import com.pessimisticit.scarcity.hunting.Alarm;
import com.pessimisticit.scarcity.hunting.Paths;
import com.pessimisticit.scarcity.hunting.Quarry;
import com.pessimisticit.scarcity.hunting.Roaming;
import com.pessimisticit.scarcity.hunting.Trail;
import com.pessimisticit.scarcity.world.model.rules.Yell;
import io.micrometer.observation.ObservationRegistry;
import java.util.random.RandomGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Brawler's choices, and what they share, from libs/hunting. */
@Configuration(proxyBeanMethods = false)
class BrawlerConfig {

    @Bean
    Paths paths(ObservationRegistry observations, CommonProperties commonProperties) {
        return new Paths(observations, commonProperties.principal());
    }

    @Bean
    Quarry quarry(Paths paths) {
        return new Quarry(paths);
    }

    @Bean
    Trail trail(Quarry quarry, Paths paths, BrawlerProperties brawlerProperties) {
        return new Trail(quarry, paths, brawlerProperties.stepSettings().maxDistance());
    }

    @Bean
    Roaming roaming(BrawlerProperties brawlerProperties, RandomGenerator rng, Paths paths) {
        return new Roaming(brawlerProperties.stepSettings().maxDistance(), brawlerProperties.searchSettings().maxAge(),
                brawlerProperties.searchSettings().maxHeardAge(), rng, paths);
    }

    @Bean
    Alarm alarm(Quarry quarry, BrawlerProperties brawlerProperties, CommonProperties commonProperties) {
        return new Alarm(quarry, brawlerProperties.alarmSettings().quiet(), commonProperties.allows(Yell.NAME));
    }

    @Bean
    Choice yellChoice(Alarm alarm) {
        return new YellChoice(alarm);
    }

    @Bean
    Choice strikeChoice(Quarry quarry, Alarm alarm) {
        return new CalmChoice(new StrikeChoice(quarry), alarm);
    }

    @Bean
    Choice traverseChoice(Trail trail, Alarm alarm) {
        return new CalmChoice(new TraverseChoice(trail), alarm);
    }

    @Bean
    Choice stepChoice(Quarry quarry, Trail trail, Roaming roaming, Alarm alarm, BrawlerProperties brawlerProperties) {
        return new CalmChoice(new StepChoice(quarry, trail, roaming, brawlerProperties), alarm);
    }

    @Bean
    Choice waitChoice(Quarry quarry, Trail trail, Roaming roaming, Alarm alarm, BrawlerProperties brawlerProperties) {
        return new CalmChoice(new WaitChoice(quarry, trail, roaming, brawlerProperties), alarm);
    }
}
