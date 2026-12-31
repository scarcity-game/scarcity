package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.CommonProperties;
import io.micrometer.observation.ObservationRegistry;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.random.RandomGenerator;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

/** The behaviours a service's own {@code application.yml} sets, if there is one, without starting it. */
public final class TestBehaviours {

    private final ConfigurableEnvironment environment;

    /** @param overrides {@code key=value}, before what the file says */
    public TestBehaviours(String... overrides) {
        this.environment = new StandardEnvironment();
        ClassPathResource file = new ClassPathResource("application.yml");
        try {
            if (file.exists()) {
                new YamlPropertySourceLoader().load("application", file)
                        .forEach(environment.getPropertySources()::addLast);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        TestPropertyValues.of(overrides).applyTo(environment);
    }

    /** Behaviours that draw from {@code rng}. */
    public Behaviours drawing(RandomGenerator rng) {
        Binder binder = Binder.get(environment);
        return new Behaviours(binder.bind("behaviours", BehaviourSettings.class).get(),
                binder.bind("controller", CommonProperties.class).get(), rng, ObservationRegistry.NOOP);
    }
}
