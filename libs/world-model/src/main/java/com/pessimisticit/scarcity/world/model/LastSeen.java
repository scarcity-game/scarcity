package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Where and when a mob last perceived {@code entity}: its position, at game time {@code time}. */
public record LastSeen(
        @JsonProperty(required = true) String entity,
        @JsonProperty(required = true) Position position,
        @JsonProperty(required = true) double time) {

    public LastSeen {
        Ids.require(ResourceKind.ENTITY.prefix(), entity);
        Check.required(position, "position");
        Check.nonNegative(time, "time");
    }
}
