package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.world.model.WorldJson;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/** {@code POST /api/world/rest} (contract: docs/actions.md, "Resting until whole"). */
@RestController
class RestingController {

    private final Rests rests;

    RestingController(Rests rests) {
        this.rests = rests;
    }

    @PostMapping(path = "/api/world/rest", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public Stage<RestEnd> rest(@RequestBody JsonNode body, Authentication auth) {
        return rests.rest(Caller.of(auth).controller(), WorldJson.MODEL.fromJson(body, RestRequest.class, "rest"));
    }
}
