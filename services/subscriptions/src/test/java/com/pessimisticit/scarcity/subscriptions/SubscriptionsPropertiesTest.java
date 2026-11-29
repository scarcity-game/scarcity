package com.pessimisticit.scarcity.subscriptions;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

/** Defaults, validation and use of the world call timeouts. */
class SubscriptionsPropertiesTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void worldTimeoutsDefaultTo3sAnd10s() {
        SubscriptionsProperties subscriptionsProperties = TestProperties.with();

        assertThat(subscriptionsProperties.worldConnectTimeout()).isEqualTo(Duration.ofSeconds(3));
        assertThat(subscriptionsProperties.worldReadTimeout()).isEqualTo(Duration.ofSeconds(10));
        assertThat(validator.validate(subscriptionsProperties)).isEmpty();
    }

    @Test
    void missingWorldTimeoutsAreRejected() {
        SubscriptionsProperties defaults = TestProperties.with();
        SubscriptionsProperties subscriptionsProperties = new SubscriptionsProperties(defaults.worldUrl(),
                defaults.jwksUri(), defaults.jwtIssuer(), defaults.authTimeout(), defaults.checksumInterval(),
                defaults.pingInterval(), defaults.maxMessageBytes(), defaults.sendBufferBytes(),
                defaults.sendTimeLimit(), null, null, defaults.drainDelay(), defaults.drainWindow());

        assertThat(validator.validate(subscriptionsProperties)).hasSize(2);
    }

    @Test
    void worldClientAppliesConfiguredTimeouts() {
        SubscriptionsProperties subscriptionsProperties =
                TestProperties.with("world-connect-timeout", "1234ms", "world-read-timeout", "5678ms");
        RestClient.Builder builder = RestClient.builder();

        new WorldClient(builder, subscriptionsProperties);

        Object factory = ReflectionTestUtils.getField(builder, "requestFactory");
        assertThat(factory).isInstanceOf(SimpleClientHttpRequestFactory.class);
        assertThat(ReflectionTestUtils.getField(factory, "connectTimeout")).isEqualTo(1234);
        assertThat(ReflectionTestUtils.getField(factory, "readTimeout")).isEqualTo(5678);
    }
}
