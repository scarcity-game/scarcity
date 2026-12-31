package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.controller.CommonProperties;
import io.micrometer.observation.ObservationRegistry;
import java.util.List;
import java.util.random.RandomGenerator;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * Plays a service's one {@link Intelligence} bean: it is made of {@link Behaviours}, and its choices are what the
 * {@link com.pessimisticit.scarcity.controller.Chooser} draws from.
 */
@AutoConfiguration
@EnableConfigurationProperties(BehaviourSettings.class)
public class BehaviourAutoConfiguration {

    @Bean
    Behaviours behaviours(BehaviourSettings settings, CommonProperties commonProperties, RandomGenerator rng,
            ObservationRegistry observations) {
        return new Behaviours(settings, commonProperties, rng, observations);
    }

    @Bean
    List<Choice> choices(Intelligence intelligence) {
        return intelligence.choices();
    }
}
