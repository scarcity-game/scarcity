package com.pessimisticit.scarcity.subscriptions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;

/**
 * Reads, from world's resource API with the subscribing user's JWT, what a subscription starts from: an
 * area's versions ({@code GET …/{area}/versions}, everything under the area) and the area itself (for its
 * {@code activeEntity}); and, for the turn feed, every area.
 */
@Component
public class WorldClient {

    private static final int PAGE_SIZE = 200;
    /** The game statuses whose areas give turns (docs/games.md, "Game status"). */
    private static final List<String> PLAYABLE = List.of("open", "idle");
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
            JsonNode areaNode = area(area, token);
            long areaVersion = areaNode.path("version").asLong();
            versions.merge(area, areaVersion, Math::max);
            return new Loaded(versions, logSeq, areaVersion, areaNode.get("activeEntity"));
        } catch (RestClientResponseException e) {
            throw new WorldException(e.getStatusCode().value(), "world answered " + e.getStatusCode().value(), e);
        }
    }

    /** The area as world returns it. */
    public JsonNode area(String area, String token) {
        try {
            return get("/api/world/resources/{id}", token, area);
        } catch (RestClientResponseException e) {
            throw new WorldException(e.getStatusCode().value(), "world answered " + e.getStatusCode().value(), e);
        }
    }

    /**
     * The areas where someone is up in every game that can be played, for the turn feed: each open or idle game
     * ({@code ?type=game&status=}), then its areas that have an {@code activeEntity}
     * ({@code ?type=area&game=&has=activeEntity}), all pages, as world returns them. A closed game's areas are left
     * out: nobody is given a turn there (docs/games.md, "Game status").
     */
    public List<JsonNode> playableAreas(String token) {
        List<JsonNode> out = new ArrayList<>();
        try {
            for (String status : PLAYABLE) {
                for (JsonNode game : pages("type=game&status={status}", token, status)) {
                    out.addAll(pages("type=area&game={game}&has=activeEntity", token, game.path("id").asText()));
                }
            }
            return out;
        } catch (RestClientResponseException e) {
            throw new WorldException(e.getStatusCode().value(), "world answered " + e.getStatusCode().value(), e);
        }
    }

    /**
     * Every item of every page of {@code ?query}; the query is a URI template, so the {@code uri} metric tag is the
     * template and not a value per game.
     */
    private List<JsonNode> pages(String query, String token, Object... variables) {
        List<JsonNode> out = new ArrayList<>();
        int page = 0;
        while (true) {
            Object[] all = Arrays.copyOf(variables, variables.length + 2);
            all[variables.length] = PAGE_SIZE;
            all[variables.length + 1] = page;
            JsonNode pageResponse = get("/api/world/resources?" + query + "&size={size}&page={page}", token, all);
            JsonNode items = pageResponse.path("items");
            items.forEach(out::add);
            page++;
            if (items.isEmpty()
                    || (long) page * pageResponse.path("size").asInt(PAGE_SIZE)
                            >= pageResponse.path("total").asLong()) {
                return out;
            }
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
