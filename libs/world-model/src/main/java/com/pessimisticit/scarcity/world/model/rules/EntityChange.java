package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Entity;

/** A change to an entity's state ({@link EffectContext#update}). */
public interface EntityChange {

    /** The entity as it is after the change to {@code entity}. */
    Entity apply(Entity entity);
}
