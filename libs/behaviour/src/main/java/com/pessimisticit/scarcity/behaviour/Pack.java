package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.behaviour.BehaviourSettings.GatherSettings;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Mind.Mode;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.List;
import java.util.Optional;

/**
 * One that hunts in a pack ({@link Species#packs}) holds back near its {@link Quarry}, unhurt, while another of its
 * species that it is told of is farther than the settings' distance from the quarry, but not past its patience
 * ({@link Mode#GATHER}). Then it goes in ({@link Mode#POUNCE}), and doesn't stop again until its quarry is out of
 * sight.
 */
record Pack(Quarry quarry, GatherSettings settings, Pause pause) implements Behaviour {

    @Override
    public Options options(Situation turn) {
        double now = turn.turnFrame().since();
        Mind before = turn.mind();
        Optional<Entity> target = quarry.target(turn);
        if (target.isEmpty()) {
            return Options.pass(before.in(Mode.HUNT, now).leaving(before.left()));
        }
        boolean ready = quarry.inReach(turn).isPresent() || new Health(turn).share() < 1.0;
        Mind mind = before.in(ready ? Mode.POUNCE : approach(turn, target.get()), now);
        return mind.mode() == Mode.GATHER ? new Options(List.of(pause.plan()), mind) : Options.pass(mind);
    }

    /** Whether it goes on, holds back for its pack, or goes in, unhurt and with {@code target} out of reach. */
    private Mode approach(Situation turn, Entity target) {
        Mind mind = turn.mind();
        boolean patient = mind.mode() != Mode.GATHER || turn.turnFrame().since() - mind.since() < settings.patience();
        if (mind.mode() == Mode.POUNCE || !patient) {
            return Mode.POUNCE;
        }
        if (turn.entity().position().distanceTo(target.position()) > settings.distance()) {
            return Mode.HUNT;
        }
        return straggles(turn, target) ? Mode.GATHER : Mode.POUNCE;
    }

    /** Whether one of its pack is still far from {@code target}: it is worth waiting for. */
    private boolean straggles(Situation turn, Entity target) {
        return turn.entity() instanceof Species self && self.packs()
                && turn.areaView().entities().values().stream()
                        .filter(mate -> !mate.id().equals(self.id()) && mate.getClass() == self.getClass())
                        .anyMatch(mate -> mate.position().distanceTo(target.position()) > settings.distance());
    }
}
