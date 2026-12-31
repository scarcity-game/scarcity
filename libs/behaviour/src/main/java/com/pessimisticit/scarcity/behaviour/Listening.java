package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Heard;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.DoubleStream;

/**
 * With nobody to fight in sight it goes toward the loudest noise it heard at most {@code maxAge} game seconds ago
 * (#1586). It knows only the direction, so it steps that way, or, with no way there, as little to a side of it as there
 * is one, and draws nothing. It never goes back toward where its last such step began ({@link Mind#left}): the
 * direction is the same wherever it stands, so beside a wall it would go to and fro between two places, a few cm apart
 * at worst, for as long as the noise lasts.
 */
record Listening(Quarry quarry, Paths paths, double maxAge) implements Behaviour {

    /** How far off a noise's direction it tries to go, in radians, in this order. */
    private static final double[] SIDES = {0.0, Math.PI / 4, -Math.PI / 4, Math.PI / 2, -Math.PI / 2};

    @Override
    public Options options(Situation turn) {
        if (quarry.target(turn).isPresent() || paths.limit(turn) <= 0.0) {
            return Options.pass(turn);
        }
        return Options.of(turn, turn.memory().heard().stream()
                .filter(noise -> noise.direction() != null && turn.turnFrame().since() - noise.time() <= maxAge)
                .max(Comparator.comparingDouble(Heard::loudness))
                .flatMap(noise -> toward(turn, noise.direction().angle()))
                .map(to -> Plan.of(Step.INSTANCE.spec(new Step.Params(to)))
                        .withMind(turn.mind().leaving(turn.entity().position()))));
    }

    /** A path leads to the floor nearest to a point inside a wall, and then into the wall: only a clear step counts. */
    private Optional<Position> toward(Situation turn, double angle) {
        Position from = turn.entity().position();
        return DoubleStream.of(SIDES)
                .mapToObj(side -> from.toward(angle + side, paths.limit(turn)))
                .flatMap(point -> paths.step(Paths.Purpose.NOISE, turn, point).stream())
                .filter(to -> !back(turn, to) && turn.clearStep(to))
                .findFirst();
    }

    /** Whether a step to {@code to} takes it nearer to where its last step toward a noise began. */
    private static boolean back(Situation turn, Position to) {
        Position left = turn.mind().left();
        return left != null && to.distanceTo(left) < turn.entity().position().distanceTo(left);
    }
}
