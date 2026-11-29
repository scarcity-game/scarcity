package com.pessimisticit.scarcity.subscriptions;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * {@code scarcity.subscriptions.*}; validated at startup.
 *
 * @param worldUrl base URL of world (no trailing path)
 * @param authTimeout close with 4401 if no auth frame arrives within this time of connecting
 * @param pingInterval WebSocket-level ping interval (keeps idle sockets alive through proxies)
 * @param worldConnectTimeout connect timeout for calls to world
 * @param worldReadTimeout read timeout for calls to world
 * @param drainDelay on shutdown, how long after readiness goes down before sockets are closed
 *     (Envoy drops the pod meanwhile)
 * @param drainWindow on shutdown, the window the 1012 closes are spread over
 */
@Validated
@ConfigurationProperties("scarcity.subscriptions")
public record SubscriptionsProperties(
        @NotBlank @DefaultValue("http://localhost:8080") String worldUrl,
        @NotBlank @DefaultValue("http://localhost:8080/api/auth/.well-known/jwks.json") String jwksUri,
        @NotBlank @DefaultValue("scarcity-auth") String jwtIssuer,
        @NotNull @DefaultValue("5s") Duration authTimeout,
        @NotNull @DefaultValue("30s") Duration checksumInterval,
        @NotNull @DefaultValue("30s") Duration pingInterval,
        @Positive @DefaultValue("65536") int maxMessageBytes,
        @Positive @DefaultValue("1048576") int sendBufferBytes,
        @NotNull @DefaultValue("10s") Duration sendTimeLimit,
        @NotNull @DefaultValue("3s") Duration worldConnectTimeout,
        @NotNull @DefaultValue("10s") Duration worldReadTimeout,
        @NotNull @DefaultValue("5s") Duration drainDelay,
        @NotNull @DefaultValue("15s") Duration drainWindow) {
}
