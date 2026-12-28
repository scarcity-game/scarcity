package com.pessimisticit.scarcity.hunting;

import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Stash;
import com.pessimisticit.scarcity.world.model.rules.PickUp;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.Comparator;
import java.util.Optional;

/**
 * Going for a prize (docs/items.md, "The prize"): one that sees a stash with one in it leaves everything else, goes
 * there and picks it up. Planned once per turn and shared by the choices ({@link #before}). With no way there now, it
 * does what it would have done.
 */
public class Grab {

    private final Paths paths;
    private final double maxDistance;
    private Situation situation;
    private Plan lastPlan;

    /** Steps of at most {@code maxDistance} metres. */
    public Grab(Paths paths, double maxDistance) {
        this.paths = paths;
        this.maxDistance = maxDistance;
    }

    /** {@code choice}, but on a turn it goes for a prize only that, if it is the action it goes by. */
    public Choice before(Choice choice) {
        return new Before(choice.name(), choice);
    }

    /** The {@code pick-up} of a prize in reach. */
    public Choice pickUp() {
        return new Before(PickUp.NAME, null);
    }

    /** This turn's {@code pick-up} or {@code step} for a prize; not feasible when there is none to go for. */
    synchronized Plan plan(Situation turn) {
        if (turn != situation) {
            lastPlan = goingFor(turn);
            situation = turn;
        }
        return lastPlan;
    }

    private Plan goingFor(Situation turn) {
        Entity self = turn.entity();
        if (!self.actions().contains(PickUp.NAME) || self instanceof Creature creature && creature.might() != null) {
            return Plan.none("it takes none");
        }
        Position from = self.position();
        Optional<Stash> nearest = turn.areaView().entities().values().stream()
                .filter(Stash.class::isInstance).map(Stash.class::cast).filter(stash -> stash.prize() != null)
                .min(Comparator.comparingDouble(stash -> stash.position().distanceTo(from)));
        if (nearest.isEmpty()) {
            return Plan.none("it sees none");
        }
        Stash stash = nearest.get();
        if (stash.position().distanceTo(from) <= PickUp.REACH) {
            return Plan.of(PickUp.spec(stash.prize()));
        }
        double limit = Math.min(maxDistance, self.stepLimit());
        return paths.step(Paths.Purpose.PRIZE, turn.areaView(), self.id(), stash.position(), limit)
                .map(to -> Plan.of(Step.INSTANCE.spec(new Step.Params(to))))
                .orElseGet(() -> Plan.none("no way to it"));
    }

    private final class Before implements Choice {

        private final String name;
        private final Choice otherwise;

        Before(String name, Choice otherwise) {
            this.name = name;
            this.otherwise = otherwise;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public Plan plan(Situation turn) {
            Plan going = Grab.this.plan(turn);
            if (going.feasible()) {
                return going.actionSpec().type().equals(name) ? going : Plan.none("it goes for a prize");
            }
            return otherwise == null ? Plan.none("a prize: " + going.reason()) : otherwise.plan(turn);
        }
    }
}
