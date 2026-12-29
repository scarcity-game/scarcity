package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Quality;
import java.util.List;
import java.util.Set;

/**
 * One item that a crafted floor has for certain (docs/areas.md, "Crafted floors").
 *
 * @param oneOf the prototypes it is one of, each as likely
 * @param quality its quality, if it takes one; null: a good one, as deep as it is
 * @param enchanted whether it is enchanted
 * @param never the names of the enchantments it never has
 */
public record Treasure(List<String> oneOf, Quality quality, boolean enchanted, Set<String> never) {

    public Treasure {
        oneOf = List.copyOf(oneOf);
        Check.of("oneOf").positive(oneOf.size());
        never = Set.copyOf(never);
    }

    /** A fine one of {@code oneOf}, not enchanted. */
    public static Treasure fine(String... oneOf) {
        return new Treasure(List.of(oneOf), Quality.FINE, false, Set.of());
    }

    /** An enchanted one of {@code oneOf}, with any enchantment that fits but those {@code never} named. */
    public static Treasure enchanted(List<String> oneOf, Set<String> never) {
        return new Treasure(oneOf, null, true, never);
    }
}
