package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Entity;
import java.util.List;

/**
 * Something that a weapon does on some of its hits (docs/action-types.md, "Procs"). A weapon names its procs, each with
 * its chance ({@code WeaponStats#procs}). Implementations are stateless, one class for each.
 */
public interface Proc {

    /** The name in a weapon's {@code procs}, and what its logged draw is {@code for}. */
    String name();

    /** Whether a hit by {@code striker} can set it off. One that can't takes no draw. */
    boolean worksFor(Entity striker);

    /** What it multiplies the damage of the hit by, beside whatever else does. */
    default double damage() {
        return 1.0;
    }

    /** What it sets off after the damage of a hit by {@code source} at {@code target}. */
    default List<EffectCall<?>> effects(String source, String target) {
        return List.of();
    }

    /** The proc {@code name} has this {@code chance} on a hit and multiplies the damage by {@code damage}. */
    record Odds(String name, double chance, double damage) {
    }
}
