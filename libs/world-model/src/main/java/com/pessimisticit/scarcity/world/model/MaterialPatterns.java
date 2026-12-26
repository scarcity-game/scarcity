package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * A game's material to pattern map (docs/areas.md, "Materials"), in the order written; in JSON, that
 * object. A generated game's is {@link #drawn} from its {@link GameSeed}'s value alone, so the same
 * seed and catalogue give the same map. It may hold entries the catalogue doesn't allow, as a stored
 * one can ({@link #valid()}).
 */
public record MaterialPatterns(@JsonValue Map<String, String> byMaterial) {

    /** The prefix of the draws' names: {@code game.pattern.<material>}. */
    public static final String PREFIX = "game.pattern.";

    /** The map of a game that has none. */
    public static final MaterialPatterns NONE = new MaterialPatterns(Map.of());

    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public MaterialPatterns {
        byMaterial = Collections.unmodifiableMap(new LinkedHashMap<>(byMaterial));
    }

    /** The map and each draw that made it, by name, in order. */
    public record Drawn(MaterialPatterns patterns, Map<String, Draw> draws) {

        public Drawn {
            draws = Collections.unmodifiableMap(new LinkedHashMap<>(draws));
        }
    }

    /**
     * The map {@code seed} makes: for each material in {@link Materials#all()} order, one of its
     * {@code patterns}: a uniform over [0, n), floored ({@code game.pattern.<material>}); a material
     * with one pattern takes it without a draw.
     */
    public static Drawn drawn(long seed) {
        SplittableRandom rng = new SplittableRandom(seed);
        Map<String, String> patterns = new LinkedHashMap<>();
        Map<String, Draw> draws = new LinkedHashMap<>();
        for (Material m : Materials.standard().all().stream().filter(Material::drawable).toList()) {
            List<String> candidates = m.patterns();
            int index = 0;
            if (candidates.size() > 1) {
                Draw.Uniform uniform = new Draws(rng).uniform(0.0, candidates.size());
                draws.put(PREFIX + m.name(), uniform);
                index = Math.min(candidates.size() - 1, (int) Math.floor(uniform.value()));
            }
            patterns.put(m.name(), candidates.get(index));
        }
        return new Drawn(new MaterialPatterns(patterns), draws);
    }

    /**
     * Each drawable material's first pattern: how a game with no drawn map, such as the test game, draws
     * its walls. A material with weight 0 is left out; a client draws it with the catalogue's default.
     */
    public static MaterialPatterns fallback() {
        Map<String, String> patterns = new LinkedHashMap<>();
        Materials.standard().all().stream().filter(Material::drawable)
                .forEach(material -> patterns.put(material.name(), material.patterns().getFirst()));
        return new MaterialPatterns(patterns);
    }

    /** Whether there are no entries, which also leaves the key out of JSON. */
    public boolean isEmpty() {
        return byMaterial.isEmpty();
    }

    /** Whether every entry names a catalogue material and one of its patterns. */
    public boolean valid() {
        return byMaterial.entrySet().stream().allMatch(entry -> problem(entry.getKey(), entry.getValue()) == null);
    }

    /**
     * These patterns, every one of which fits the catalogue.
     *
     * @throws IllegalArgumentException naming {@code materialPatterns} and the first that doesn't
     */
    MaterialPatterns checked() {
        byMaterial.forEach((material, pattern) -> {
            String problem = problem(material, pattern);
            if (problem != null) {
                throw new IllegalArgumentException("materialPatterns: " + problem);
            }
        });
        return this;
    }

    /** What is wrong with drawing {@code material} with {@code pattern}; null if nothing. */
    private static String problem(String material, String pattern) {
        Material known = Materials.standard().find(material).orElse(null);
        if (known == null) {
            return "unknown material '" + material + "'";
        }
        if (pattern == null || !known.patterns().contains(pattern)) {
            return material + " is never drawn with '" + pattern + "' (its patterns are " + known.patterns() + ")";
        }
        return null;
    }
}
