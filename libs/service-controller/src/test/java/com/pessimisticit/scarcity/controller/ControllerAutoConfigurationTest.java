package com.pessimisticit.scarcity.controller;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** A service starts with its principal, its weights and auth's JWKS, and not without. */
class ControllerAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ControllerAutoConfiguration.class))
            .withBean(Choice.class, () -> Fixtures.named("wait"))
            .withBean(SimpleMeterRegistry.class)
            .withBean(ObservationRegistry.class, ObservationRegistry::create)
            .withPropertyValues("controller.principal=tester", "controller.weights.wait=1");

    @Test
    void itNeedsAuthsJwks() {
        runner.withPropertyValues("controller.jwk-set-uri=http://localhost:1/jwks.json")
                .run(context -> assertThat(context).hasSingleBean(TurnEndpoint.class));
        runner.run(context -> assertThat(context).hasFailed());
    }
}
