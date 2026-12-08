package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * What an entity is drawn as (docs/resources.md, "Appearance"): a sprite {@code category} of
 * {@code content/sprites}, a colour for each of its paint slots, the {@code overlays} its prototype always wears
 * (the diver's lantern) and those of its {@code equipment}. Written on the entity, derived from its prototype, never
 * stored.
 *
 * @param colours   paint slot to {@code #rrggbb}, in the order given
 * @param overlays  overlay names, empty for none
 * @param equipment overlay names of what it wears, empty for none
 */
public record Appearance(@JsonProperty(required = true) String category,
        @JsonProperty(required = true) Map<String, String> colours, List<String> overlays, List<String> equipment) {

    private static final Pattern COLOUR = Pattern.compile("#[0-9a-f]{6}");

    public Appearance {
        Check.text(category, "category");
        Check.required(colours, "colours");
        colours.forEach((slot, colour) -> {
            Check.text(slot, "colours");
            if (colour == null || !COLOUR.matcher(colour).matches()) {
                throw new IllegalArgumentException("colours: " + slot + " is not #rrggbb: " + colour);
            }
        });
        colours = Collections.unmodifiableMap(new LinkedHashMap<>(colours));
        overlays = overlays == null ? List.of() : List.copyOf(overlays);
        equipment = equipment == null ? List.of() : List.copyOf(equipment);
    }
}
