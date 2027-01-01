package com.pessimisticit.scarcity.resourcemodel;

import org.springframework.jdbc.core.JdbcTemplate;

/** {@code pg_notify(channel, payload)} through the caller's transaction. */
public class PostgresChannelPublisher implements ChannelPublisher {

    private final JdbcTemplate jdbc;

    public PostgresChannelPublisher(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void publish(Channel channel, String payload) {
        jdbc.query("SELECT pg_notify(?, ?)", rs -> {
        }, channel.name(), payload);
    }
}
