package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/** What an area's floor is made of (docs/areas.md, "Floors"). It is only how the floor looks: no rule reads it. */
public enum Floor {
    @JsonProperty("dirt") DIRT,
    @JsonProperty("clay") CLAY,
    @JsonProperty("sand") SAND,
    @JsonProperty("moss") MOSS,
    @JsonProperty("flagstone") FLAGSTONE,
    /** Dark, bare rock. */
    @JsonProperty("rock") ROCK,
    /** Dark, packed soil. */
    @JsonProperty("soil") SOIL
}
