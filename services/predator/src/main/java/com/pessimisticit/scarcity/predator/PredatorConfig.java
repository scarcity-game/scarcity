package com.pessimisticit.scarcity.predator;

import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.controller.CommonProperties;
import com.pessimisticit.scarcity.hunting.Paths;
import com.pessimisticit.scarcity.hunting.Quarry;
import com.pessimisticit.scarcity.hunting.Roaming;
import com.pessimisticit.scarcity.world.model.rules.Step;
import com.pessimisticit.scarcity.world.model.rules.Wait;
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
        Paths paths = new Paths(observations, commonProperties.principal());
        double maxDistance = settings.stepSettings().maxDistance();
        return new Hunter(settings, new Quarry(paths),
                new Roaming(maxDistance, settings.searchSettings().maxAge(), rng, paths),
                new Flight(maxDistance, paths), rng);
    }

    @Bean
    Choice strikeChoice(Hunter hunter) {
        return new HuntChoice(Strike.NAME, hunter);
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
