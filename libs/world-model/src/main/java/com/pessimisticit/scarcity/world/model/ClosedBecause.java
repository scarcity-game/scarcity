package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Why a game was closed: its {@code closedBecause} (docs/games.md, "Game status"; #503). */
public enum ClosedBecause implements WireNamed {
    /** Its owner gave it up (#572), or the service playing it ended it. */
    @JsonProperty("abandoned") ABANDONED,
    /** A player picked up the prize at the bottom of its dungeon. */
    @JsonProperty("won") WON,
    /** Every character in it died. */
    @JsonProperty("died") DIED,
    /** Nobody acted in it for the sweep's {@code closeAfter}. */
    @JsonProperty("idle") IDLE
}
