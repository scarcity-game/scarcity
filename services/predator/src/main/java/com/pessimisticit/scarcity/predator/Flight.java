package com.pessimisticit.scarcity.predator;

import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.ClearStep;
import com.pessimisticit.scarcity.hunting.Leg;
import com.pessimisticit.scarcity.hunting.Paths;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** How a badly hurt beast gets out of its foes' sight. No draws. */
final class Flight {

    /** How many hiding places are tried for a way there, nearest first. */
    private static final int PLACES = 8;
    /** How many directions are looked at for a step away, when there is nowhere to hide. */
    private static final int DIRECTIONS = 16;

    private final double maxDistance;
    private final Paths paths;

    Flight(double maxDistance, Paths paths) {
        this.maxDistance = maxDistance;
        this.paths = paths;
    }

    /** A step of the flight, and the place it leads to hide in; null when it only leads away. */
    record Run(Position to, Position goal) {
    }

    /** Whether it is out of its foes' sight where it is, as far as it knows. */
    boolean hidden(Situation turn) {
        return new Cover(turn).hides(turn.entity().position());
    }

    /**
     * The next step out of sight: on to {@code goal} (null: none yet) while that still hides it, else to the nearest
     * place that does and that it can reach before its foes, else straight away from them. Empty when it is cornered.
     */
    Optional<Run> run(Situation turn, Position goal) {
        double limit = Math.min(maxDistance, Step.reach(turn.entity()));
        if (turn.entity().radius() == null || limit <= 0.0) {
            return Optional.empty();
        }
        Cover cover = new Cover(turn);
        return Stream.concat(Stream.ofNullable(goal).filter(cover::hides), cover.places().limit(PLACES))
                .flatMap(place -> toward(turn, place, limit).stream())
                .findFirst()
                .or(() -> away(turn, cover, limit));
    }

    private Optional<Run> toward(Situation turn, Position place, double limit) {
        return paths.path(Paths.Purpose.FLEE, turn.areaView(), turn.entity().id(), place)
                .filter(route -> !route.isEmpty())
                .map(route -> new Run(new Leg(turn.entity().position(), route.getFirst()).atMost(limit), place));
    }

    /** The clear step that ends farthest from the nearest foe, if that is farther than here. */
    private Optional<Run> away(Situation turn, Cover cover, double limit) {
        Position from = turn.entity().position();
        double now = cover.nearestThreat(from);
        return IntStream.range(0, DIRECTIONS)
                .mapToObj(direction -> ClearStep.along(from, direction * 2 * Math.PI / DIRECTIONS, limit))
                .filter(to -> cover.nearestThreat(to) > now && ClearStep.clear(turn.areaView(), turn.entity(), to))
                .max(Comparator.comparingDouble(cover::nearestThreat))
                .map(to -> new Run(to, null));
    }
}
