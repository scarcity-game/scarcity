package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.UnseenAttack;
import java.util.Optional;

/**
 * The unseen attack a mob still acts on: one with a direction, at most {@code maxAge} game seconds old
 * (docs/actions.md, "Unseen attacks").
 */
record UnderFire(double maxAge) {

    Optional<UnseenAttack> attack(Situation turn) {
        return Optional.ofNullable(turn.memory().unseenAttack())
                .filter(attack -> attack.direction() != null && turn.turnFrame().since() - attack.time() <= maxAge);
    }
}
