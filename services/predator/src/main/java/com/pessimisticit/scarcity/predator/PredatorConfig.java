package com.pessimisticit.scarcity.predator;

import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.controller.CommonProperties;
import com.pessimisticit.scarcity.hunting.Paths;
import com.pessimisticit.scarcity.world.model.rules.Sleep;
import com.pessimisticit.scarcity.world.model.rules.Step;
import com.pessimisticit.scarcity.world.model.rules.Traverse;
import com.pessimisticit.scarcity.world.model.rules.Wait;
import com.pessimisticit.scarcity.world.model.rules.Yell;
import io.micrometer.observation.ObservationRegistry;
import java.util.random.RandomGenerator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The hunter, and the choice of each action it may plan. */
@Configuration(proxyBeanMethods = false)
class PredatorConfig {

    @Bean
    Hunter hunter(PredatorProperties settings, CommonProperties commonProperties, RandomGenerator rng,
            ObservationRegistry observations) {
        return new Hunter(settings, new Paths(observations, commonProperties.principal()), rng,
                commonProperties.allows(Yell.NAME), commonProperties.allows(Sleep.NAME));
    }

    @Bean
    Choice sleepChoice(Hunter hunter) {
        return new HuntChoice(Sleep.NAME, hunter);
    }

    @Bean
    Choice yellChoice(Hunter hunter) {
        return new HuntChoice(Yell.NAME, hunter);
    }

    @Bean
    Choice strikeChoice(Hunter hunter) {
        return new HuntChoice(Strike.NAME, hunter);
    }

    @Bean
    Choice traverseChoice(Hunter hunter) {
        return new HuntChoice(Traverse.NAME, hunter);
    }

    @Bean
    Choice stepChoice(Hunter hunter) {
        return new HuntChoice(Step.INSTANCE.name(), hunter);
    }

    @Bean
    Choice waitChoice(Hunter hunter) {
        return new HuntChoice(Wait.INSTANCE.name(), hunter);
    }
}
