package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.controller.CommonProperties;
import com.pessimisticit.scarcity.controller.Slumber;
import com.pessimisticit.scarcity.hunting.Alarm;
import com.pessimisticit.scarcity.hunting.Paths;
import com.pessimisticit.scarcity.hunting.Quarry;
import com.pessimisticit.scarcity.hunting.Roaming;
import com.pessimisticit.scarcity.hunting.Trail;
import com.pessimisticit.scarcity.world.model.rules.Sleep;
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
    Slumber slumber(BrawlerProperties brawlerProperties, CommonProperties commonProperties) {
        return new Slumber(brawlerProperties.sleepSettings().quiet(), commonProperties.allows(Sleep.NAME));
    }

    @Bean
    Rest rest(Slumber slumber, Alarm alarm) {
        return new Rest(slumber, alarm);
    }

    @Bean
    Choice sleepChoice(Slumber slumber) {
        return slumber.choice();
    }

    @Bean
    Choice yellChoice(Slumber slumber, Alarm alarm) {
        return slumber.unless(new YellChoice(alarm));
    }

    @Bean
    Choice strikeChoice(Quarry quarry, Rest rest) {
        return rest.unless(new StrikeChoice(quarry));
    }

    @Bean
    Choice traverseChoice(Trail trail, Rest rest) {
        return rest.unless(new TraverseChoice(trail));
    }

    @Bean
    Choice stepChoice(Quarry quarry, Trail trail, Roaming roaming, Rest rest, BrawlerProperties brawlerProperties) {
        return rest.unless(new StepChoice(quarry, trail, roaming, brawlerProperties));
    }

    @Bean
    Choice waitChoice(Quarry quarry, Trail trail, Roaming roaming, Rest rest, BrawlerProperties brawlerProperties) {
        return rest.unless(new WaitChoice(quarry, trail, roaming, brawlerProperties));
    }

    /** What comes before every other choice: falling asleep, then yelling. */
    record Rest(Slumber slumber, Alarm alarm) {

        /** {@code choice}, but not feasible when either is. */
        Choice unless(Choice choice) {
            return slumber.unless(new CalmChoice(choice, alarm));
        }
    }
}
