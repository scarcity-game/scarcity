package com.pessimisticit.scarcity.world.model.mob;

import com.pessimisticit.scarcity.world.model.Content;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Every mob class's prototype, by prototype name: the mobs that are classes, not JSON ({@link Species}), from the game's {@link Content}. */
public final class Mobs {

    private static final Map<String, Species> PROTOTYPES = load();

    private Mobs() {
    }

    /** The prototype {@code name} when a mob class has it; empty otherwise. */
    public static Optional<Species> prototype(String name) {
        return Optional.ofNullable(PROTOTYPES.get(name));
    }

    /** Every mob class's prototype, by name. */
    public static Map<String, Species> all() {
        return PROTOTYPES;
    }

    private static Map<String, Species> load() {
        Content content = Content.get();
        Map<String, Species> byName = new LinkedHashMap<>();
        content.species().stream()
                .map(Species::prototypeEntity)
                .forEach(species -> {
                    if (byName.putIfAbsent(species.prototype(), species) != null) {
                        throw new IllegalStateException("two mob classes are " + species.prototype());
                    }
                });
        return Collections.unmodifiableMap(byName);
    }
}
