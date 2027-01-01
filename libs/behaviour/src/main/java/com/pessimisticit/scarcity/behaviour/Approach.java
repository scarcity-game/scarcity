package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.RayCast;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The way to where it strikes its target from. To a free place near it ({@link Stand}), if it can get there past
 * everyone, round those who fight: no further than half round the outside of them beyond the straight line, which is
 * enough to get to the target's far side.
 *
 * <p>With no such place it takes the way straight to the target that it would have if nobody else were there, stepping
 * round whoever is in it where that is no further either, and else up to them, to wait its turn. A passage is queued
 * at: it isn't walked round, though the floor's cells, told to keep out of where others are, would lead that way, one
 * way from here and another from the next step. Round creatures it goes only locally ({@link Paths#hop}). Where those
 * who are in the way leave no way at all, or none it can set out on, it has none.
 */
final class Approach {

    /** How near a place must be to go there round whoever is in between: farther off, which to take can wait. */
    private static final double HOP = 4.0;

    private final Paths paths;
    private final Situation turn;
    private final Stand stand;

    Approach(Paths paths, Situation turn, Entity target) {
        this.paths = paths;
        this.turn = turn;
        this.stand = new Stand(turn.entity(), target);
    }

    Optional<List<Position>> route() {
        // Only the best place gets a search: a turn's dearest part, and another place seldom does better.
        return stand.free(turn.areaView())
                .filter(this::hops)
                .findFirst()
                .flatMap(this::round)
                .or(this::straight);
    }

    /** The way to the straight place: past nobody but the target, stepping round who is in it. */
    private Optional<List<Position>> straight() {
        Position place = stand.clearOf(turn.areaView());
        return paths.pathPast(Paths.Purpose.QUARRY, turn, place, stand.others(turn.areaView()))
                .flatMap(alone -> alone.isEmpty() || clear(alone) ? Optional.of(alone) : blocked(alone, place));
    }

    /**
     * {@code alone}, gone round those in it if it can be. Empty when with them there is no way to {@code place}, and
     * the way with them where that one can't set out either: it is cut off just when that says so ({@link Fight}).
     */
    private Optional<List<Position>> blocked(List<Position> alone, Position place) {
        return paths.path(Paths.Purpose.QUARRY, turn, place)
                .map(among -> setsOut(among) ? around(alone).orElseGet(() -> either(alone, among)) : among);
    }

    /**
     * {@code alone}, unless it can't set out and {@code among} gets past everyone, no further round: then that. A way
     * that ends in somebody's back would lead a step off and the next one here again.
     */
    private List<Position> either(List<Position> alone, List<Position> among) {
        return !setsOut(alone) && clear(among) && length(among) <= length(alone) + further() ? among : alone;
    }

    /** {@link #detour}, but with every place taken there is nowhere to get round them to. */
    private Optional<List<Position>> around(List<Position> alone) {
        return stand.free(turn.areaView()).findAny().flatMap(_ -> detour(alone));
    }

    /** {@code way}, its first {@link #HOP} metres at most gone round whoever is in them. */
    private Optional<List<Position>> detour(List<Position> way) {
        Position corner = way.getFirst();
        Position next = new Leg(turn.entity().position(), corner).atMost(HOP);
        return Optional.of(next)
                .filter(point -> stand.fits(turn.areaView(), point))
                .flatMap(this::round)
                .map(round -> Stream.concat(round.stream(), way.stream().skip(next.equals(corner) ? 1 : 0)).toList());
    }

    /** The way to {@code place} round whoever is near, if it sets out now and isn't too far round. */
    private Optional<List<Position>> round(Position place) {
        double direct = turn.entity().position().distanceTo(place);
        return paths.hop(Paths.Purpose.QUARRY, turn, place)
                .filter(way -> !way.isEmpty() && clear(way) && setsOut(way) && length(way) <= direct + further());
    }

    /** How much further round than straight a way may be: half round the target, outside those who stand at it. */
    private double further() {
        return Math.PI * (stand.near() + 2 * turn.entity().radius());
    }

    private boolean hops(Position place) {
        Entity self = turn.entity();
        return self.position().distanceTo(place) <= HOP && new RayCast(turn.areaView())
                .wallBetween(self, self.withPosition(place), turn.areaView().area().wallRadius(self)).isEmpty();
    }

    private boolean setsOut(List<Position> way) {
        return new Leg(turn.entity().position(), way.getFirst())
                .step(turn.areaView(), turn.entity().id(), paths.limit(turn)).isPresent();
    }

    private double length(List<Position> way) {
        double metres = 0.0;
        Position from = turn.entity().position();
        for (Position corner : way) {
            metres += from.distanceTo(corner);
            from = corner;
        }
        return metres;
    }

    /**
     * Whether no creature is in the way of any leg: a way that couldn't be mended is returned anyway
     * ({@code libs/pathfinding}), and ends in the back of whoever is in it.
     */
    private boolean clear(List<Position> way) {
        List<Entity> others = stand.others(turn.areaView());
        others.add(stand.target());
        Position from = turn.entity().position();
        for (Position corner : way) {
            if (hits(from, corner, others)) {
                return false;
            }
            from = corner;
        }
        return true;
    }

    private boolean hits(Position from, Position to, List<Entity> others) {
        double length = from.distanceTo(to);
        return length > 0.0 && others.stream().anyMatch(other -> other.shape().contact(from,
                from.vectorTo(to).over(length),
                turn.areaView().area().radiusBetween(turn.entity(), other)) < length);
    }
}
