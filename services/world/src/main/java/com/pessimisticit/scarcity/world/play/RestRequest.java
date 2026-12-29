package com.pessimisticit.scarcity.world.play;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;

/**
 * The body of {@code POST /api/world/rest} (docs/actions.md, "Resting until whole").
 *
 * @param ifVersion the entity version the choice was made on; null: any
 */
record RestRequest(@JsonProperty(required = true) String entity, Long ifVersion) {

    RestRequest {
        Check.of("entity").text(entity);
    }
}
