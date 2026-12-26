package com.pessimisticit.scarcity.world.model.mob;

import com.pessimisticit.scarcity.world.model.Content;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Every mob class's prototype, by prototype name: the mobs that are classes, not JSON ({@link Species}), from the
 * game's {@link Content}.
 */
public final class Mobs {

    private static final Mobs STANDARD = new Mobs(Content.get().species());

    private final Map<String, Species> byName;

    private Mobs(List<Species> blanks) {
        Map<String, Species> found = new LinkedHashMap<>();
        blanks.stream()
                .map(Species::prototypeEntity)
                .forEach(species -> {
                    if (found.putIfAbsent(species.prototype(), species) != null) {
                        throw new IllegalStateException("two mob classes are " + species.prototype());
                    }
                });
        this.byName = Collections.unmodifiableMap(found);
    }

    /** The mob classes of the game's {@link Content}. */
    public static Mobs standard() {
        return STANDARD;
    }

    /** The prototype {@code name} when a mob class has it; empty otherwise. */
    public Optional<Species> prototype(String name) {
        return Optional.ofNullable(byName.get(name));
    }

    /** Every mob class's prototype, by name. */
    public Map<String, Species> all() {
        return byName;
    }

}
