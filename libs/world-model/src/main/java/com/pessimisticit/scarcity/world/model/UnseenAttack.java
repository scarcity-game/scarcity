package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * An attack on a mob by one it didn't perceive (docs/actions.md, "Unseen attacks"): all it learns of it, so never who,
 * how far or where. Keys it doesn't know are ignored, so an older pod reads what a newer one saved.
 *
 * @param direction roughly where it came from; null when from right there
 * @param time the game time of the attack
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record UnseenAttack(Compass direction, @JsonProperty(required = true) double time) {

    public UnseenAttack {
        Check.of("time").nonNegative(time);
    }
}
