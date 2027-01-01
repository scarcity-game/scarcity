package com.pessimisticit.scarcity.chat;

import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

/** Which games there are, asked of world's resource API with the caller's own JWT. */
@Component
class GameDirectory {

    private static final Logger LOG = LoggerFactory.getLogger(GameDirectory.class);
    private static final int REMEMBERED = 1024;

    private final RestClient rest;
    /**
     * Games world has shown somebody, least recently asked for first. One answer serves every user because any
     * signed-in user can open any game: once world restricts that, this must be kept per user, and for a while only.
     */
    private final Map<String, Boolean> found;

    GameDirectory(RestClient.Builder builder, ChatProperties chatProperties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) chatProperties.world().connectTimeout().toMillis());
        factory.setReadTimeout((int) chatProperties.world().readTimeout().toMillis());
        this.rest = builder.requestFactory(factory).baseUrl(chatProperties.world().url()).build();
        this.found = Collections.synchronizedMap(new Remembered());
    }

    private static final class Remembered extends LinkedHashMap<String, Boolean> {

        private static final long serialVersionUID = 1L;

        Remembered() {
            super(16, 0.75f, true);
        }

        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest) {
            return size() > REMEMBERED;
        }
    }

    /**
     * Returns only if world shows {@code token}'s user the game.
     *
     * @throws ResponseStatusException 404 if it doesn't or {@code gameId} isn't a game's id, 503 if it can't say
     */
    void require(String gameId, String token) {
        if (!ResourceKind.GAME.owns(gameId)) {
            throw noSuchGame();
        }
        if (found.get(gameId) != null) {
            return;
        }
        try {
            rest.get().uri("/api/world/resources/{id}", gameId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound e) {
            throw noSuchGame();
        } catch (RestClientException e) {
            LOG.warn("world could not be asked for {}: {}", gameId, e.toString());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "the game could not be looked up");
        }
        found.put(gameId, Boolean.TRUE);
    }

    private static ResponseStatusException noSuchGame() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "no such game");
    }
}
