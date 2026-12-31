package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Uses;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Effect;
import com.pessimisticit.scarcity.world.model.rules.EffectCall;
import java.util.Optional;

/**
 * Something that a charge ({@link Uses.Use}) does about damage to its wearer (docs/action-types.md, "Answers to
 * damage"). {@code damage} asks each in turn and spends the charge of those that answer. Implementations are stateless,
 * one class for each.
 */
interface Answer {

    /** The name in a damage's {@code answers}. */
    String name();

    /** The charge it takes, one for each time it answers. */
    Uses.Use use();

    /** Whether it negates damage that would leave the wearer with {@code hpAfter}. */
    default boolean negates(double hpAfter) {
        return false;
    }

    /**
     * What it sets off, as the wearer's own, after a melee blow by {@code striker} that cost {@code wearer} hp and left
     * it alive; empty when it can't.
     *
     * @param damage what a blow it strikes hurts by
     */
    default Optional<EffectCall<?>> retort(Entity wearer, Entity striker, AreaView areaView,
            Effect<Damage.Params> damage) {
        return Optional.empty();
    }
}
