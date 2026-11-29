package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * The colour of a creature's blood (docs/resources.md, "Bodies"), and so of the stains its wounds
 * leave. Not all blood is red: copper-based blood is blue, an insect's is yellow or green.
 */
public enum BloodColor {
    @JsonProperty("red") RED,
    @JsonProperty("blue") BLUE,
    @JsonProperty("green") GREEN,
    @JsonProperty("yellow") YELLOW,
    @JsonProperty("black") BLACK
}
