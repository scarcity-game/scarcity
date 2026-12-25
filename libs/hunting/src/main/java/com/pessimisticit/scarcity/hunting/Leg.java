package com.pessimisticit.scarcity.hunting;

import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.Optional;

/** A straight way from {@code from} to {@code to}. */
public record Leg(Position from, Position to) {

    /** The point on it at most {@code limit} metres along. */
    public Position atMost(double limit) {
        double distance = from.distanceTo(to);
        if (distance <= limit) {
            return to;
        }
        return new Position(from.x() + (to.x() - from.x()) * limit / distance,
                from.y() + (to.y() - from.y()) * limit / distance);
    }

    /**
     * Where a step of {@code moverId}, at its start, ends that goes at most {@code limit} metres along it. Empty when
     * world's own rule refuses that step, as when the mover already touches somebody it would move toward: nothing about
     * it is drawn, so it would be planned and refused again for ever, with the whole area waiting for this turn.
     */
    public Optional<Position> step(AreaView view, String moverId, double limit) {
        Position end = atMost(limit);
        try {
            Step.INSTANCE.validate(new Step.Params(end), new Actor(moverId, view.peek(moverId), view));
            return Optional.of(end);
        } catch (InvalidAction e) {
            return Optional.empty();
        }
    }
}
