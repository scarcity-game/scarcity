package com.pessimisticit.scarcity.predator;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.behaviour.BehaviourAutoConfiguration;
import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.controller.Chooser;
import com.pessimisticit.scarcity.controller.CommonProperties;
import com.pessimisticit.scarcity.controller.Planner;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Position;
import io.micrometer.observation.ObservationRegistry;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/** What {@code controller.weights.yell} does, through the service's own settings and beans. */
class YellWeightTest {

    /** Its beans and settings, with no server. */
    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(CommonProperties.class)
    @Import({Predator.class, BehaviourAutoConfiguration.class, Chooser.class})
    static class Beans {

        @Bean
        RandomGenerator rng() {
            return new SplittableRandom(1);
        }

        @Bean
        ObservationRegistry observations() {
            return ObservationRegistry.NOOP;
        }
    }

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(Beans.class);

    private static String firstAct(ApplicationContext context) {
        return new Planner(context.getBean(Chooser.class), 1.0).decide(turn()).answer().actionSpec().type();
    }

    @Test
    void itYellsAtANewFoeUnlessTheWeightIsZeroAndThenItFightsAtOnce() {
        runner.run(context -> assertThat(firstAct(context)).isEqualTo("yell"));
        runner.withPropertyValues("controller.weights.yell=0")
                .run(context -> assertThat(firstAct(context)).isEqualTo("strike"));
    }

    private static Choice.Situation turn() {
        return Den.turn(Den.beast("lynx", Den.SELF, new Position(1.5, 1.5), 1.0), 1.0, Memory.NONE,
                Den.hero(new Position(2.2, 1.5)));
    }
}
