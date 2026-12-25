package com.pessimisticit.scarcity.microbe;

import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.controller.CommonProperties;
import com.pessimisticit.scarcity.controller.Slumber;
import com.pessimisticit.scarcity.world.model.rules.Sleep;
import java.util.random.RandomGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Microbe's choices: to sleep, or else one of the others. */
@Configuration(proxyBeanMethods = false)
class MicrobeConfig {

    @Bean
    Slumber slumber(MicrobeProperties microbeProperties, CommonProperties commonProperties) {
        return new Slumber(microbeProperties.sleepSettings().quiet(), commonProperties.allows(Sleep.NAME));
    }

    @Bean
    Choice sleepChoice(Slumber slumber) {
        return slumber.choice();
    }

    @Bean
    Choice stepChoice(Slumber slumber, MicrobeProperties microbeProperties, RandomGenerator rng) {
        return slumber.unless(new StepChoice(microbeProperties, rng));
    }

    @Bean
    Choice strikeChoice(Slumber slumber) {
        return slumber.unless(new StrikeChoice());
    }

    @Bean
    Choice waitChoice(Slumber slumber, MicrobeProperties microbeProperties) {
        return slumber.unless(new WaitChoice(microbeProperties));
    }
}
