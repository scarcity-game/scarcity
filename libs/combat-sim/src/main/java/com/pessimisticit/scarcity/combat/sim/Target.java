package com.pessimisticit.scarcity.combat.sim;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What a fighter of one level should achieve: the loadout it is judged with at this level, and P(fighter wins)
 * against each creature.
 *
 * @param loadout the loadout whose results are held to the targets at this level
 * @param wins P(fighter wins) by species
 */
public record Target(
        @JsonProperty(required = true) String loadout,
        @JsonProperty(required = true) Map<String, Double> wins) {

    public Target {
        Check.of("loadout").text(loadout);
        wins.forEach((species, probability) -> Check.of("wins." + species).probability(probability));
        wins = Collections.unmodifiableMap(new LinkedHashMap<>(wins));
    }
}
