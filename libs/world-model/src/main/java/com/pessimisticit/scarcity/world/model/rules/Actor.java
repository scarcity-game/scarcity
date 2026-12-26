package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Entity;
import java.util.Objects;

/** The entity an action runs on: its id, its state and the area around it. */
public record Actor(String id, Entity entity, AreaView areaView) {

    public Actor {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(entity, "state");
        Objects.requireNonNull(areaView, "area");
    }

    /** How much quicker than usual it does things now ({@link Capacity#SPEED}). */
    public double quickness() {
        return entity.changed(Capacity.SPEED, 1.0, areaView.time());
    }
}
