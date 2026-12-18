package com.pessimisticit.scarcity.combat.sim;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What the fighter carries and how it spent its skill points to use it.
 *
 * @param items item prototypes ({@code fine-longsword} names a quality), all equipped
 * @param skills the skills it has trained at each fighter level ({@link Roster#levelKey}): an illustrative spend of
 *     the 2 points each level after the first gives, each point adding 1 to a skill; a level it names none for has none
 */
public record Loadout(
        @JsonProperty(required = true) List<String> items,
        @JsonProperty(required = true) Map<String, Map<String, Double>> skills) {

    public Loadout {
        items.forEach(ItemPrototypes::get);
        items = List.copyOf(items);
        Map<String, Map<String, Double>> byLevel = new LinkedHashMap<>();
        skills.forEach((level, row) -> {
            row.forEach((skill, value) -> Check.nonNegative(value, "skills." + level + "." + skill));
            byLevel.put(level, Collections.unmodifiableMap(new LinkedHashMap<>(row)));
        });
        skills = Collections.unmodifiableMap(byLevel);
    }

    /** The skills it has at the level {@code levelKey}; none when it names none. */
    Map<String, Double> skillsAt(String levelKey) {
        return skills.getOrDefault(levelKey, Map.of());
    }
}
