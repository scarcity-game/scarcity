package com.pessimisticit.scarcity.chat;

/** Who is sending: the JWT's {@code sub} and {@code username}. */
public record Sender(String userId, String username) {
}
