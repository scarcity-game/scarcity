package com.pessimisticit.scarcity.microbe;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.behaviour.BehaviourAutoConfiguration;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.Chooser;
import com.pessimisticit.scarcity.controller.CommonProperties;
import com.pessimisticit.scarcity.controller.Planner;
import com.pessimisticit.scarcity.controller.TurnFrame;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.TurnAnswer;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import io.micrometer.observation.ObservationRegistry;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/** A creature microbe plays, through the service's own settings and beans, turn after turn with nothing about. */
class SleepTest {

    private static final String AREA = "area:00000000-0000-4000-8000-000000000002";
    private static final String SELF = "entity:00000000-0000-4000-8000-0000000000e1";

    /** Its beans and settings, with no server. */
    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(CommonProperties.class)
    @Import({Microbe.class, BehaviourAutoConfiguration.class, Chooser.class})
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

    /** The game time at which a slime first up at 5 falls asleep, taking a turn a second; -1: not in 200 turns. */
    private static double asleepAt(Chooser chooser) {
        Entity slime = Prototypes.standard().get("green-slime").withPosition(new Position(0.0, 0.0)).withId(SELF)
                .withVersion(1);
        Planner planner = new Planner(chooser, 1.0);
        Memory memory = Memory.NONE;
        for (double time = 5.0; time < 205.0; time += 1.0) {
            TurnAnswer answer = planner.decide(new Situation(new TurnFrame(AREA, SELF, 1, time), slime,
                    AreaView.of(AREA, new Area("room", time), Map.of(SELF, slime)), Factions.standard(), memory))
                    .answer();
            memory = memory.withMind(answer.mind());
            if (answer.actionSpec().type().equals("sleep")) {
                assertThat(answer.reported().path("choices").toString()).as("nothing else was drawn from")
                        .isEqualTo("[\"sleep\"]");
                return time;
            }
        }
        return -1.0;
    }

    @Test
    void itFallsAsleepOnceItHasBeenQuietForLongUnlessItsWeightIsZero() {
        runner.run(context -> assertThat(asleepAt(context.getBean(Chooser.class))).isEqualTo(35.0));
        runner.withPropertyValues("controller.weights.sleep=0")
                .run(context -> assertThat(asleepAt(context.getBean(Chooser.class))).isEqualTo(-1.0));
    }
}
