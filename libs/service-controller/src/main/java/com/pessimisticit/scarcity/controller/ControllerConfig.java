package com.pessimisticit.scarcity.controller;

import io.micrometer.core.instrument.MeterRegistry;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.SplittableRandom;
import java.util.TreeMap;
import java.util.random.RandomGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The clock, the outcome counters and the seeded source of the controller's draws. */
@Configuration(proxyBeanMethods = false)
public class ControllerConfig {

    private static final Logger LOG = LoggerFactory.getLogger(ControllerConfig.class);

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /** How the turns ended, in either mode. */
    @Bean
    OutcomeCounters outcomeCounters(CommonProperties commonProperties, MeterRegistry meters, Clock clock) {
        return new OutcomeCounters(commonProperties.principal(), meters, clock);
    }

    /** All of the controller's draws; the seed is logged so a run can be replayed. */
    @Bean
    RandomGenerator draws(CommonProperties props) {
        long seed = props.seed() != null ? props.seed() : new SecureRandom().nextLong();
        LOG.info("{} playing ({} mode) with seed {}, weights {}", props.principal(), props.mode(), seed,
                new TreeMap<>(props.weights()));
        return new SplittableRandom(seed);
    }
}
