package com.pessimisticit.scarcity.resourcemodel;

/**
 * Publishes a raw payload, under Postgres's 8000 bytes, on a channel. Call inside the writing transaction:
 * delivery happens only on commit.
 */
public interface ChannelPublisher {
    void publish(Channel channel, String payload);
}
