package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.controller.CommonProperties;
import com.pessimisticit.scarcity.hunting.Paths;
import com.pessimisticit.scarcity.hunting.Quarry;
import com.pessimisticit.scarcity.hunting.Roaming;
import com.pessimisticit.scarcity.hunting.Trail;
import io.micrometer.observation.ObservationRegistry;
import java.util.random.RandomGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** What brawler's choices share, from libs/hunting. */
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
                rng, paths);
    }
}
