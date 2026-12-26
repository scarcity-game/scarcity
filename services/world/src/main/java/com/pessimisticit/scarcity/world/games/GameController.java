package com.pessimisticit.scarcity.world.games;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Owner;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.WorldJsonException;
import com.pessimisticit.scarcity.world.play.Caller;
import java.net.URI;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
/**
 * {@code POST /api/world/games}, {@code GET /api/world/games/profiles} (contract: docs/games.md,
 * "New games", #455) and {@code POST /api/world/games/{id}/abandon} ("Game status", #572).
 */
@RestController
public class GameController {

    private static final String PREFIX = "/api/world/";

    /** By name, in the order they are listed: the arena first. */
    private final Map<String, GameProfile> gameProfiles;
    private final GameAbandon gameAbandon;

    GameController(List<GameProfile> profiles, GameAbandon gameAbandon) {
        this.gameProfiles = new LinkedHashMap<>();
        profiles.stream().sorted(Comparator.comparing(GameProfile::name))
                .forEach(profile -> this.gameProfiles.put(profile.name(), profile));
        this.gameAbandon = gameAbandon;
    }

    /** The body of a {@code POST}: a profile's name and its options. */
    record GameRequest(@JsonProperty(required = true) String profile, @JsonProperty(required = true) JsonNode options) {
    }

    record Profile(String name, Object options) {
    }

    record Profiles(List<Profile> profiles) {
    }

    @GetMapping(path = PREFIX + "games/profiles", produces = MediaType.APPLICATION_JSON_VALUE)
    public Profiles profiles() {
        return new Profiles(gameProfiles.values().stream()
                .map(profile -> new Profile(profile.name(), profile.options()))
                .toList());
    }

    @PostMapping(path = PREFIX + "games", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> create(@RequestBody JsonNode body, Authentication auth) {
        GameRequest request = WorldJson.MODEL.fromJson(body, GameRequest.class, "game");
        Optional<Owner> owner = Caller.of(auth).owner();
        if (owner.isEmpty()) {
            return error(HttpStatus.FORBIDDEN, "only a user may make a game");
        }
        GameProfile profile = gameProfiles.get(request.profile());
        if (profile == null) {
            throw new WorldJsonException("game at 'profile': unknown profile '" + request.profile() + "', known: "
                    + gameProfiles.keySet(), "profile", null);
        }
        Games.Made made = profile.make(request.options(), owner.get());
        return ResponseEntity.created(URI.create(PREFIX + "resources/" + made.game()))
                .contentType(MediaType.APPLICATION_JSON).body(made);
    }

    /** The owner gives the game up: it is closed ({@code abandoned}), and the 200 body is the game as it now is. */
    @PostMapping(path = PREFIX + "games/{gameId}/abandon", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> abandon(@PathVariable String gameId, Authentication auth) {
        if (!(Caller.of(auth).controller() instanceof Controller.User user)) {
            return error(HttpStatus.FORBIDDEN, "only the game's owner may abandon it");
        }
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
                .body(WorldJson.MODEL.toTree(gameAbandon.abandon(gameId, user.sub())));
    }

    @ExceptionHandler(GameAbandon.Refused.class)
    ResponseEntity<Map<String, String>> refused(GameAbandon.Refused ex) {
        HttpStatus status = switch (ex.refusal()) {
            case UNKNOWN -> HttpStatus.NOT_FOUND;
            case NOT_OWNER -> HttpStatus.FORBIDDEN;
            case NOT_PLAYABLE -> HttpStatus.CONFLICT;
        };
        return error(status, ex.getMessage());
    }

    @ExceptionHandler(WorldJsonException.class)
    ResponseEntity<Map<String, String>> invalid(WorldJsonException ex) {
        return error(HttpStatus.BAD_REQUEST, ex.getMessage());
    }


    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Map<String, String>> malformed(HttpMessageNotReadableException unused) {
        return error(HttpStatus.BAD_REQUEST, "malformed body");
    }
    private static ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("error", message == null ? status.getReasonPhrase() : message));
    }
}
