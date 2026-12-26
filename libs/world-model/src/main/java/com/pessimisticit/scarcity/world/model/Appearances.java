package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The appearances of the prototypes that are data, not a class ({@code /appearances.json}): the pebble, the stairs,
 * the player, the diver. A mob class gives its own ({@link com.pessimisticit.scarcity.world.model.mob.Species}).
 * The file also holds how each item looks worn ({@link Look}), by item prototype (whatever its quality).
 */
public final class Appearances {

    private Appearances() {
    }

    /** The content's file, read on first use. */
    private static final class Standard {
        private static final File FILE = Content.get().read("/appearances.json", File.class);

        private static final Map<String, Appearance> APPEARANCES =
                Collections.unmodifiableMap(new LinkedHashMap<>(FILE.appearances()));

        private static final Map<String, Look> LOOKS =
                Collections.unmodifiableMap(new LinkedHashMap<>(FILE.equipment()));

        private Standard() {
        }
    }

    /** The file's shape: {@code {"appearances": {prototype: appearance}, "equipment": {item prototype: look}}}. */
    record File(@JsonProperty(required = true) Map<String, Appearance> appearances,
            @JsonProperty(required = true) Map<String, Look> equipment) {
    }

    /**
     * How an item looks worn (docs/creatures.md, "Appearance"): the overlay drawn on the wearer, at an anchor of its
     * frames, in the item's own {@code colours} (its {@code body}, {@code accent}, {@code detail}); and
     * {@code recolour}, colours it paints over the wearer's own (body armour: {@code primary}, {@code secondary}),
     * only on the slots the wearer has.
     *
     * @param colours  the overlay's paint slot to {@code #rrggbb}
     * @param recolour the wearer's paint slot to {@code #rrggbb}; empty for none
     */
    public record Look(@JsonProperty(required = true) String overlay, Map<String, String> colours,
            Map<String, String> recolour) {
        public Look {
            Check.of("overlay").text(overlay);
            colours = colours == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(colours));
            recolour = recolour == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(recolour));
        }

    }

    /**
     * An item worn: its {@link Look} and the {@link Quality} it was made with (null for the common quality).
     */
    public record Dress(Look look, Quality quality) {
        /** What a client draws on the wearer. */
        public Appearance.Worn worn() {
            return new Appearance.Worn(look.overlay(), look.colours(), quality == null ? null : quality.label());
        }
    }

    /** The appearance of {@code prototype}; empty when it has none in the file. */
    public static Optional<Appearance> of(String prototype) {
        return Optional.ofNullable(Standard.APPEARANCES.get(prototype));
    }

    /** Every appearance of the file, in its order. */
    public static Map<String, Appearance> standard() {
        return Standard.APPEARANCES;
    }

    /**
     * How the item of a creature's {@code wearing} entry (its prototype, with its quality's word in front when it
     * has one: {@link Quality#worn}) looks worn; empty when it isn't drawn.
     */
    public static Optional<Dress> worn(String entry) {
        return Optional.ofNullable(Standard.LOOKS.get(Quality.prototypeOfWorn(entry)))
                .map(look -> new Dress(look, Quality.ofWorn(entry)));
    }

    /** How each item looks worn, by item prototype, in the file's order. */
    public static Map<String, Look> looks() {
        return Standard.LOOKS;
    }
}
