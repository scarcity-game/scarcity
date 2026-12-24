package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * The colour of an area's floor (docs/resources.md, "Floors"), by name: a client picks the shade. None is grey, which is
 * how a client draws floor that is only remembered.
 */
public enum FloorColor {
    @JsonProperty("umber") UMBER,
    @JsonProperty("clay") CLAY,
    @JsonProperty("sand") SAND,
    @JsonProperty("moss") MOSS,
    @JsonProperty("slate") SLATE
}
