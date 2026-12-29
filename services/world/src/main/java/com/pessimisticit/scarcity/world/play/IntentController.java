package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.world.model.WorldJson;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/** {@code POST /api/world/intents} (contract: docs/actions.md, "Intents"). */
@RestController
class IntentController {

    private final CountedIntents countedIntents;

    IntentController(CountedIntents countedIntents) {
        this.countedIntents = countedIntents;
    }

    @PostMapping(path = "/api/world/intents", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public Intents.Advanced post(@RequestBody JsonNode body, Authentication auth) {
        return countedIntents.post(Caller.of(auth).controller(),
                WorldJson.MODEL.fromJson(body, IntentRequest.class, "intent"));
    }
}
