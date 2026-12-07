package com.pessimisticit.scarcity.resourcemodel;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.DriverManager;
import java.time.Duration;
import org.junit.jupiter.api.Test;

/**
 * Tests the listening state of {@link ChangeSubscriber} implementations.
 */
class SubscriberListeningTest extends AbstractDbTest {

    @Test
    void isListeningIsTrueOnTheWiredSubscriber() throws Exception {
        assertThat(subscriber.awaitListening(Duration.ofSeconds(15))).isTrue();
        assertThat(subscriber.isListening()).isTrue();
    }

    @Test
    void isListeningFollowsStartAndStop() throws Exception {
        ChangeSubscriber subscriber = new PostgresChangeSubscriber(() -> DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword()));
        assertThat(subscriber.isListening()).isFalse();
        subscriber.start();
        try {
            assertThat(subscriber.awaitListening(Duration.ofSeconds(15))).isTrue();
            assertThat(subscriber.isListening()).isTrue();
        } finally {
            subscriber.stop();
        }
        assertThat(subscriber.isListening()).isFalse();
    }
}
