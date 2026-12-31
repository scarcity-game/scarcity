package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.Optional;
import java.util.stream.DoubleStream;

/**
 * A step one way, for a mob that knows only a direction: toward a noise or an unseen attack, or away from the latter.
 * It steps that way, or, with no way there, as little to a side of it as there is one. It never goes back toward where
 * its last such step began ({@link com.pessimisticit.scarcity.world.model.Mind#left}): the direction is the same
 * wherever it stands, so beside a wall it would go to and fro between two places, a few cm apart at worst, for as long
 * as it lasts. No draws.
 *
 * @param mayTurnRound a new direction may point back the way it came, and lifts that rule; then it never sets out
 *     backwards, as on a way round something, or it would return and go to and fro after all
 */
record Heading(Paths paths, boolean mayTurnRound) {

    /** How far off the direction it tries to go, in radians, in this order. */
    private static final double[] SIDES = {0.0, Math.PI / 4, -Math.PI / 4, Math.PI / 2, -Math.PI / 2};

    /** Less than this far along a direction, in metres, is rounding: a step square to it. */
    private static final double ROUNDING = 1e-6;

    /**
     * Where a step toward {@code angle} ends; empty when it can't step or there is no way. A path leads to the floor
     * nearest to a point inside a wall, and then into the wall, so only a clear step counts.
     */
    Optional<Position> step(Situation turn, Paths.Purpose purpose, double angle) {
        double limit = paths.limit(turn);
        if (limit <= 0.0) {
            return Optional.empty();
        }
        Position from = turn.entity().position();
        Position left = turn.mind().left();
        boolean held = left != null && !(mayTurnRound && along(left, from, angle) < -ROUNDING);
        return DoubleStream.of(SIDES)
                .mapToObj(side -> from.toward(angle + side, limit))
                .flatMap(point -> paths.step(purpose, turn, point).stream())
                .filter(to -> !mayTurnRound || along(from, to, angle) >= -ROUNDING)
                .filter(to -> !(held && to.distanceTo(left) < from.distanceTo(left)) && turn.clearStep(to))
                .findFirst();
    }

    /** How far the step from {@code from} to {@code to} takes it toward {@code angle}. */
    private static double along(Position from, Position to, double angle) {
        return (to.x() - from.x()) * Math.cos(angle) + (to.y() - from.y()) * Math.sin(angle);
    }
}
