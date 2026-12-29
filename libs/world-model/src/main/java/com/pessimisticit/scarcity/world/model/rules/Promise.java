package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Check;
import java.util.List;
import java.util.Set;

/**
 * A find that every game has on one of a few floors, wherever its draws put it (docs/areas.md, "What lies on a
 * floor"). Of a {@code count} item it is as many as one find ever is ({@link Find#most}).
 *
 * @param oneOf the prototypes it is one of, each as likely as among the other finds there
 * @param enchanted whether it is enchanted; if not, it isn't
 * @param depths the depths of which one has it, each as likely
 */
public record Promise(Set<String> oneOf, boolean enchanted, List<Integer> depths) {

    public Promise {
        oneOf = Set.copyOf(oneOf);
        Check.of("oneOf").positive(oneOf.size());
        depths = List.copyOf(depths);
        Check.of("depths").positive(depths.size());
    }

    /** Whether every game has it on the same floor. */
    boolean settled() {
        return depths.size() == 1;
    }
}
