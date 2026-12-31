package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Entity;

/** How well the mob is on its {@code turn}, with what it has healed since its last. */
record Health(Situation turn) {

    double hp() {
        return now().hp();
    }

    /** Its hp as a share of its max. */
    double share() {
        Entity now = now();
        return now.hp() == null || now.maxHp() == null ? 1.0 : now.hp() / now.maxHp();
    }

    private Entity now() {
        return turn.entity().asOf(turn.turnFrame().since());
    }
}
