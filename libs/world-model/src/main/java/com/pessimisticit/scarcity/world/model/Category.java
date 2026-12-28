package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A creature's body category (docs/items.md, "Equipment"): the same name as its sprite category
 * ({@code humanoid}, {@code canine}), and the equipment {@link Slot}s every creature of it has. The standard
 * categories are {@code /categories.json}; a creature names its own in {@code category}, from its prototype.
 *
 * @param slots in {@link Slot} order, each once; empty for a body that wears nothing
 */
public record Category(@JsonProperty(required = true) List<Slot> slots) {

    private static final Map<String, Category> STANDARD = load();

    public Category {
        Check.of("slots").required(slots);
        slots.forEach(slot -> Check.of("slots").required(slot));
        EnumSet<Slot> set = slots.isEmpty() ? EnumSet.noneOf(Slot.class) : EnumSet.copyOf(slots);
        if (set.size() != slots.size()) {
            throw new IllegalArgumentException("slots: a slot listed twice in " + slots);
        }
        slots = List.copyOf(set);
    }

    /** The file's shape: {@code {"categories": {name: {"slots": [...]}}}}. */
    record File(@JsonProperty(required = true) Map<String, Category> categories) {
    }

    /** The category named {@code name}; empty when there is none. */
    public static Optional<Category> of(String name) {
        return Optional.ofNullable(STANDARD.get(name));
    }

    /** Every category, in the file's order. */
    public static Map<String, Category> standard() {
        return STANDARD;
    }

    private static Map<String, Category> load() {
        return Collections.unmodifiableMap(
                new LinkedHashMap<>(WorldJson.MODEL.fromResource("/categories.json", File.class).categories()));
    }

    /** @throws IllegalArgumentException if {@code name} is given and there is no such category */
    static void require(String name) {
        if (name != null && of(Check.of("category").text(name)).isEmpty()) {
            throw new IllegalArgumentException("category: unknown '" + name + "', not one of " + standard().keySet());
        }
    }
}
