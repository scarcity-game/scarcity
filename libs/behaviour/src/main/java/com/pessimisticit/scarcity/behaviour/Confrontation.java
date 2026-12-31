package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Mind.Mode;
import com.pessimisticit.scarcity.world.model.UnseenAttack;
import com.pessimisticit.scarcity.world.model.mob.Species;

/**
 * Whether somebody provokes a creature that otherwise minds nobody: one that has attacked it is in sight, or something
 * it is hostile to has come within its species' {@link Species#confrontedWithin}, or it is attacked by one it doesn't
 * perceive. It stays provoked while it sees anyone it is hostile to, and until {@code patience} game seconds after
 * ({@link Mind#provoked}). A species that is
 * {@link Species#timid} flees all that while ({@link Mode#FLEE}). It only sets the mind, so it lets every turn pass.
 */
record Confrontation(Quarry quarry, double patience) implements Behaviour {

    @Override
    public Options options(Situation turn) {
        double now = turn.turnFrame().since();
        Mind mind = turn.mind();
        Double at = confronted(turn) || mind.provoked() != null && quarry.target(turn).isPresent()
                ? Double.valueOf(now)
                : attacked(turn, mind.provoked());
        if (at != null) {
            Mind provoked = mind.provokedAt(at);
            return Options.pass(turn.entity() instanceof Species species && species.timid()
                    ? provoked.in(Mode.FLEE, now).toward(mind.goal()).leaving(mind.left()) : provoked);
        }
        if (mind.provoked() != null && now - mind.provoked() < patience) {
            return Options.pass(turn);
        }
        // Calm, whatever it was about: it may have been another intelligence's until now.
        return Options.pass(mind.in(Mode.HUNT, now).stuckAt(null).provokedAt(null));
    }

    /** When an unseen attack provokes it anew, one later than {@code provoked} (null: calm); null for none. */
    private Double attacked(Situation turn, Double provoked) {
        UnseenAttack attack = turn.memory().unseenAttack();
        boolean news = attack != null && turn.turnFrame().since() - attack.time() < patience
                && (provoked == null || attack.time() > provoked);
        return news ? Double.valueOf(attack.time()) : null;
    }

    private boolean confronted(Situation turn) {
        Entity self = turn.entity();
        double within = self instanceof Species species ? species.confrontedWithin() : 0.0;
        return self.foes().stream().anyMatch(turn.areaView()::exists)
                || quarry.target(turn).filter(foe -> foe.position().distanceTo(self.position()) <= within).isPresent();
    }
}
