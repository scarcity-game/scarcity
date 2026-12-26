package com.pessimisticit.scarcity.combat.sim;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What the character carries and how it spent its skill points to use it.
 *
 * @param items the items it carries, each a prototype and a quality, all equipped; absent for its background's kit
 * @param points the skill points it has spent by each character level ({@link Roster#levelKey}), skill to points: an
 *     illustrative spend of the points each level after the first gives, each raising the skill by the character's
 *     aptitude for it; a level it names none for has spent none
 */
public record Loadout(
        List<ItemTemplate> items,
        @JsonProperty(required = true) Map<String, Map<String, Integer>> points) {

    public Loadout {
        items = items == null ? null : List.copyOf(items);
        Map<String, Map<String, Integer>> byLevel = new LinkedHashMap<>();
        points.forEach((level, row) -> {
            row.forEach((skill, value) -> Check.of("points." + level + "." + skill).positive(value));
            byLevel.put(level, Collections.unmodifiableMap(new LinkedHashMap<>(row)));
        });
        points = Collections.unmodifiableMap(byLevel);
    }

    /** The points it has spent by the level {@code levelKey}; none when it names none. */
    Map<String, Integer> pointsAt(String levelKey) {
        return points.getOrDefault(levelKey, Map.of());
    }
}
