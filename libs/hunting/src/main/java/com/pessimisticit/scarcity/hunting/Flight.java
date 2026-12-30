package com.pessimisticit.scarcity.hunting;

import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** How a hunter gets out of its foes' sight. No draws. */
public final class Flight {

    /** How many hiding places are tried for a way there, nearest first. */
    private static final int PLACES = 8;
    /** How many directions are looked at for a step away, when there is nowhere to hide. */
    private static final int DIRECTIONS = 16;

    private final double maxDistance;
    private final Paths paths;

    /** Steps of at most {@code maxDistance} metres. */
    public Flight(double maxDistance, Paths paths) {
        this.maxDistance = maxDistance;
        this.paths = paths;
    }

    /** A step of the flight, and the place it leads to hide in; null when it only leads away. */
    public record Run(Position to, Position goal) {
    }

    /** Whether it is out of its foes' sight where it is, as far as it knows. */
    public boolean hidden(Situation turn) {
        return new Cover(turn).hides(turn.entity().position());
    }

    /**
     * The next step out of sight: on to {@code goal} (null: none yet) while that still hides it, else to the nearest
     * place that does and that it can reach before its foes, else straight away from them. Empty when it is cornered.
     */
    public Optional<Run> run(Situation turn, Position goal) {
        return hide(turn, goal).or(() -> away(turn));
    }

    /** The same, but empty with nowhere to hide that it can reach. */
    public Optional<Run> hide(Situation turn, Position goal) {
        double limit = limit(turn);
        if (limit <= 0.0) {
            return Optional.empty();
        }
        Cover cover = new Cover(turn);
        return Stream.concat(Stream.ofNullable(goal).filter(cover::hides), cover.places().limit(PLACES))
                .flatMap(place -> toward(turn, place, limit).stream())
                .findFirst();
    }

    /** The longest step it may take; 0 when it can't. */
    private double limit(Situation turn) {
        return turn.entity().radius() == null ? 0.0 : Math.min(maxDistance, turn.entity().stepLimit());
    }

    private Optional<Run> toward(Situation turn, Position place, double limit) {
        return paths.step(Paths.Purpose.FLEE, turn.areaView(), turn.entity().id(), place, limit)
                .map(to -> new Run(to, place));
    }

    /** The clear step that ends farthest from the nearest foe, if that is farther than here. */
    private Optional<Run> away(Situation turn) {
        double limit = limit(turn);
        if (limit <= 0.0) {
            return Optional.empty();
        }
        Cover cover = new Cover(turn);
        Position from = turn.entity().position();
        double now = cover.nearestThreat(from);
        return IntStream.range(0, DIRECTIONS)
                .mapToObj(direction -> from.toward(direction * 2 * Math.PI / DIRECTIONS, limit))
                .filter(to -> cover.nearestThreat(to) > now && turn.clearStep(to))
                .max(Comparator.comparingDouble(cover::nearestThreat))
                .map(to -> new Run(to, null));
    }
}
