package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/** A rough direction in an area, one of eight: north is up, the way y grows ({@link Position#compassTo}). */
public enum Compass {
    @JsonProperty("north") NORTH,
    @JsonProperty("north-east") NORTH_EAST,
    @JsonProperty("east") EAST,
    @JsonProperty("south-east") SOUTH_EAST,
    @JsonProperty("south") SOUTH,
    @JsonProperty("south-west") SOUTH_WEST,
    @JsonProperty("west") WEST,
    @JsonProperty("north-west") NORTH_WEST;

    /** Its angle in radians, anticlockwise from east, the way x grows. */
    public double angle() {
        return Math.PI / 2 - ordinal() * 2 * Math.PI / values().length;
    }
}
