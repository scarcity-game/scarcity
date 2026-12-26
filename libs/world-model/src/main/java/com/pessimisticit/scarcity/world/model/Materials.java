package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The materials catalogue, {@code /materials.json} (docs/areas.md, "Materials"): every
 * {@link Material}, in the file's order, which is the order generation draws over them.
 */
public final class Materials {

    /**
     * The marker material of the walls on an area's outline (weight 0: never drawn as a level's
     * material, and not in a game's {@code materialPatterns}); it is always drawn with its own pattern.
     */
    public static final String BEDROCK = "bedrock";

    private static final Materials STANDARD = read("/materials.json");

    private final Map<String, Material> byName;

    private Materials(Map<String, Material> byName) {
        this.byName = byName;
    }

    /** The file's shape: {@code {"materials": [...]}}. */
    record Catalogue(@JsonProperty(required = true) List<Material> materials) {
    }

    /** The catalogue the game is made of. */
    public static Materials standard() {
        return STANDARD;
    }

    /** Every material, in the catalogue's order. */
    public List<Material> all() {
        return List.copyOf(byName.values());
    }

    /**
     * The material of this name.
     *
     * @throws IllegalArgumentException if there is none
     */
    public Material get(String name) {
        Material material = byName.get(Check.of("material").text(name));
        if (material == null) {
            throw new IllegalArgumentException("material: unknown material '" + name + "'");
        }
        return material;
    }

    /** The material of this name, if the catalogue has it. */
    public Optional<Material> find(String name) {
        return Optional.ofNullable(name == null ? null : byName.get(name));
    }

    private static Materials read(String path) {
        Map<String, Material> byName = new LinkedHashMap<>();
        for (Material m : WorldJson.MODEL.fromResource(path, Catalogue.class).materials()) {
            if (byName.put(m.name(), m) != null) {
                throw new IllegalStateException(path + ": material " + m.name() + " is listed twice");
            }
        }
        return new Materials(byName);
    }
}
