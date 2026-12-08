package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The appearances of the prototypes that are data, not a class ({@code /appearances.json}): the pebble, the stairs,
 * the player, the diver. A mob class gives its own ({@link com.pessimisticit.scarcity.world.model.mob.Species}).
 */
public final class Appearances {

    private static final Map<String, Appearance> STANDARD = load();

    private Appearances() {
    }

    /** The file's shape: {@code {"appearances": {prototype: appearance}}}. */
    record File(@JsonProperty(required = true) Map<String, Appearance> appearances) {
    }

    /** The appearance of {@code prototype}; empty when it has none in the file. */
    public static Optional<Appearance> of(String prototype) {
        return Optional.ofNullable(STANDARD.get(prototype));
    }

    /** Every appearance of the file, in its order. */
    public static Map<String, Appearance> standard() {
        return STANDARD;
    }

    private static Map<String, Appearance> load() {
        return Collections.unmodifiableMap(
                new LinkedHashMap<>(WorldJson.fromResource("/appearances.json", File.class).appearances()));
    }
}
