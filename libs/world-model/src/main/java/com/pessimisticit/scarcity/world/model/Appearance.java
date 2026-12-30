package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * What an entity is drawn as (docs/creatures.md, "Appearance"): a sprite {@code category} of
 * {@code content/sprites}, a colour for each of its paint slots, the {@code overlays} its prototype always wears
 * (the stairs' chevrons) and what it wears, {@code equipment}: each an overlay in the item's own colours. Written on
 * the entity, derived from its prototype, never stored.
 *
 * @param colours   paint slot to {@code #rrggbb}, in the order given
 * @param overlays  overlay names, empty for none
 * @param equipment what it wears that is drawn, in slot order; empty for none
 */
public record Appearance(@JsonProperty(required = true) String category,
        @JsonProperty(required = true) Map<String, String> colours, List<String> overlays, List<Worn> equipment) {

    /**
     * An item drawn, on its wearer or lying alone: an overlay, in the item's colours (its paint slot to
     * {@code #rrggbb}).
     *
     * @param colours the overlay's paint slots; the wearer's {@code outline} for any it doesn't give
     * @param quality the word of the item's {@link Quality} ({@code fine}), which a client marks it with; null for
     *                the common quality
     */
    public record Worn(@JsonProperty(required = true) String overlay, Map<String, String> colours, String quality) {
        public Worn {
            Check.of("overlay").text(overlay);
            colours = colours == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(colours));
            colours.forEach((slot, colour) -> checkColour(slot, colour));
            if (quality != null) {
                Check.of("quality").text(quality);
            }
        }
    }

    private static final Pattern COLOUR = Pattern.compile("#[0-9a-f]{6}");

    public Appearance {
        Check.of("category").text(category);
        Check.of("colours").required(colours);
        colours.forEach(Appearance::checkColour);
        colours = Collections.unmodifiableMap(new LinkedHashMap<>(colours));
        overlays = overlays == null ? List.of() : List.copyOf(overlays);
        equipment = equipment == null ? List.of() : List.copyOf(equipment);
    }

    /**
     * This appearance dressed in {@code dress}, in order: each look's {@code recolour} painted over the slots this has
     * (a later look over an earlier), and what it draws added to {@code equipment}.
     */
    public Appearance dressed(List<Appearances.Dress> dress) {
        Map<String, String> painted = new LinkedHashMap<>(colours);
        List<Worn> worn = new ArrayList<>(equipment);
        for (Appearances.Dress piece : dress) {
            piece.look().recolour().forEach(painted::replace);
            worn.add(piece.worn());
        }
        return new Appearance(category, painted, overlays, worn);
    }

    private static void checkColour(String slot, String colour) {
        Check.of("colours").text(slot);
        if (colour == null || !COLOUR.matcher(colour).matches()) {
            throw new IllegalArgumentException("colours: " + slot + " is not #rrggbb: " + colour);
        }
    }
}
