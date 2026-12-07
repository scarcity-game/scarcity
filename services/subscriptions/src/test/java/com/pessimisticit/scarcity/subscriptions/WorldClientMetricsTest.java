package com.pessimisticit.scarcity.subscriptions;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.stream.Collectors;

import com.sun.net.httpserver.HttpServer;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.observation.DefaultMeterObservationHandler;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

/** The {@code uri} tag of {@code http.client.requests} is the URI template, not a value per area or game. */
class WorldClientMetricsTest {

    private HttpServer server;
    private MeterRegistry meterRegistry;
    private WorldClient worldClient;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            String body;
            if (path.endsWith("/versions")) {
                body = "{\"versions\":{},\"logSeq\":1}";
            } else if (path.equals("/api/world/resources")) {
                body = "{\"items\":[{\"id\":\"game:g\"}],\"size\":200,\"total\":1}";
            } else {
                body = "{\"version\":1}";
            }
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        meterRegistry = new SimpleMeterRegistry();
        ObservationRegistry observationRegistry = ObservationRegistry.create();
        observationRegistry.observationConfig().observationHandler(new DefaultMeterObservationHandler(meterRegistry));
        SubscriptionsProperties subscriptionsProperties =
                TestProperties.with("world-url", "http://127.0.0.1:" + server.getAddress().getPort());
        worldClient = new WorldClient(RestClient.builder().observationRegistry(observationRegistry),
                subscriptionsProperties);
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void uriTagIsTheTemplateForEveryArea() {
        worldClient.fetch("area:one", "t");
        worldClient.fetch("area:two", "t");
        worldClient.playableAreas("t");

        Set<String> uris = meterRegistry.find("http.client.requests").timers().stream()
                .map(entry -> entry.getId().getTag("uri"))
                .collect(Collectors.toSet());
        assertThat(uris).containsExactlyInAnyOrder(
                "/api/world/resources/{id}/versions",
                "/api/world/resources/{id}",
                "/api/world/resources?type=game&status={status}&size={size}&page={page}",
                "/api/world/resources?type=area&game={game}&has=activeEntity&size={size}&page={page}");
    }
}
