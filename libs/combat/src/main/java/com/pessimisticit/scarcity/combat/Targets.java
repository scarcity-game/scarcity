package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import java.util.List;

/** Whom {@code self} could attack, near or far: all it sees that can be hurt. None when it can't attack at all. */
record Targets(Actor self) {

    List<String> ids() {
        if (self.entity().radius() == null || self.entity().attributes() == null) {
            return List.of();
        }
        return self.seen().stream().filter(other -> other.damageable() && other.radius() != null)
                .map(Entity::id).toList();
    }
}
