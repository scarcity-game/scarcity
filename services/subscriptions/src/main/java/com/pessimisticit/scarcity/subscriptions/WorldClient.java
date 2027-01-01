package com.pessimisticit.scarcity.subscriptions;

import java.util.HashMap;
import java.util.Map;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;

/**
 * Reads, from world's resource API with the subscribing user's JWT, what a subscription starts from: an
 * area's versions ({@code GET …/{area}/versions}, everything under the area), the area itself (for its
 * {@code activeEntity}) and the game it is in.
 */
@Component
public class WorldClient {

    private final RestClient rest;

    WorldClient(RestClient.Builder builder, SubscriptionsProperties subscriptionsProperties) {
        SimpleClientHttpRequestFactory factory =
                new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) subscriptionsProperties.worldConnectTimeout().toMillis());
        factory.setReadTimeout((int) subscriptionsProperties.worldReadTimeout().toMillis());
        this.rest = builder.requestFactory(factory).baseUrl(subscriptionsProperties.worldUrl()).build();
    }

    /** world answered with a non-2xx status (or something unusable: 502). */
    public static class WorldException extends RuntimeException {
        private final int status;

        WorldException(int status, String message, Throwable cause) {
            super(message, cause);
            this.status = status;
        }

        public int status() {
            return status;
        }
    }

    /**
     * What a subscription starts from: every resource's version, the area's log head ({@code logSeq}, null if
     * world didn't say), and the area's {@code activeEntity} (null when nobody is) at {@code areaVersion}.
     */
    public record Loaded(Map<String, Long> versions, Long logSeq, long areaVersion, JsonNode activeEntity) {
    }

    public Loaded fetch(String area, String token) {
        try {
            JsonNode versionsResponse = get("/api/world/resources/{id}/versions", token, area);
            Map<String, Long> versions = new HashMap<>();
            versionsResponse.path("versions").properties()
                    .forEach(entry -> versions.put(entry.getKey(), entry.getValue().asLong()));
            Long logSeq = versionsResponse.path("logSeq").isNumber() ? versionsResponse.path("logSeq").asLong() : null;
            JsonNode areaNode = get("/api/world/resources/{id}", token, area);
            long areaVersion = areaNode.path("version").asLong();
            versions.merge(area, areaVersion, Math::max);
            return new Loaded(versions, logSeq, areaVersion, areaNode.get("activeEntity"));
        } catch (RestClientResponseException e) {
            throw new WorldException(e.getStatusCode().value(), "world answered " + e.getStatusCode().value(), e);
        }
    }

    /**
     * The id of the game that holds {@code area}, or null if world lists none. An area never moves to another, so this
     * is read on the first load only.
     */
    public String gameOf(String area, String token) {
        try {
            JsonNode game = get("/api/world/resources?type=game&child={area}", token, area).path("items").path(0);
            return game.path("id").isString() ? game.path("id").asString() : null;
        } catch (RestClientResponseException e) {
            throw new WorldException(e.getStatusCode().value(), "world answered " + e.getStatusCode().value(), e);
        }
    }

    /** A GET of a URI template with its variables (never a concatenated URI: the metric tag would be per value). */
    private JsonNode get(String uriTemplate, String token, Object... variables) {
        JsonNode body = rest.get().uri(uriTemplate, variables)
                .header("Authorization", "Bearer " + token)
                .retrieve()
                .body(JsonNode.class);
        if (body == null) {
            throw new WorldException(502, "empty answer from world", null);
        }
        return body;
    }
}
