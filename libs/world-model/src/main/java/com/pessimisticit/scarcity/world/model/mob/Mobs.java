package com.pessimisticit.scarcity.world.model.mob;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** Every mob class's prototype, by prototype name: the mobs that are classes, not JSON ({@link Species}). */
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
        Map<String, Species> byName = new LinkedHashMap<>();
        Stream.of(Adder.defaults(), CaveBat.defaults(), CaveSpider.defaults(), Crow.defaults(),
                FloatingEye.defaults(), Ghost.defaults(), GiantNewt.defaults(), GiantWasp.defaults(),
                Goblin.defaults(), GreenSlime.defaults(), Imp.defaults(), Kobold.defaults(), Mouse.defaults(),
                Skeleton.defaults(), Toadstool.defaults(), WildBoar.defaults(), WildDog.defaults(),
                Wildcat.defaults(), Wyrmling.defaults(), YoungOgre.defaults())
                .forEach(species -> {
                    if (byName.putIfAbsent(species.prototype(), species) != null) {
                        throw new IllegalStateException("two mob classes are " + species.prototype());
                    }
                });
        return Collections.unmodifiableMap(byName);
    }
}
