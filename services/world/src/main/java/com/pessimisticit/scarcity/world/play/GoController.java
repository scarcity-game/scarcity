package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.world.model.WorldJson;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/** {@code POST /api/world/go} (contract: docs/actions.md, "Going somewhere"). */
@RestController
class GoController {

    private final Walks walks;

    GoController(Walks walks) {
        this.walks = walks;
    }

    @PostMapping(path = "/api/world/go", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public Stage<WalkEnd> go(@RequestBody JsonNode body, Authentication auth) {
        return walks.go(Caller.of(auth).controller(), WorldJson.MODEL.fromJson(body, GoRequest.class, "go"));
    }
}
