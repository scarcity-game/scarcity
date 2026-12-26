package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.rules.Noise;

/**
 * A noise a mob heard (docs/actions.md, "Hearing"): what {@code hear} tells a player's character, so never where it was
 * or who made it. Keys it doesn't know are ignored, so an older pod reads what a newer one saved.
 *
 * @param loudness how loud it was where the mob was
 * @param direction roughly where it came from; null when it was right there
 * @param time the game time it sounded
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Heard(
        @JsonProperty(required = true) Noise.Kind kind,
        @JsonProperty(required = true) double loudness,
        Compass direction,
        @JsonProperty(required = true) double time) {

    public Heard {
        Check.of("kind").required(kind);
        Check.of("loudness").positive(loudness);
        Check.of("time").nonNegative(time);
    }
}
