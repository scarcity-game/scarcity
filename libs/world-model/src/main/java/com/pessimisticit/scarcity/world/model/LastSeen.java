package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Where and when a mob last perceived {@code entity}: its position, at game time {@code time}. Unknown keys are
 * ignored, as in {@link Memory}.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LastSeen(
        @JsonProperty(required = true) String entity,
        @JsonProperty(required = true) Position position,
        @JsonProperty(required = true) double time) {

    public LastSeen {
        ResourceKind.ENTITY.requireId(entity);
        Check.of("position").required(position);
        Check.of("time").nonNegative(time);
    }
}
