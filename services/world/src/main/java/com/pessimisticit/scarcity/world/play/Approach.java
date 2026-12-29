package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Segment;
import com.pessimisticit.scarcity.world.model.Sweep;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The way of {@code walker} up to {@code target}, to {@code gap} metres from it, edge to edge. */
record Approach(Walker walker, Entity target, double gap) {

    /** Halvings that find where a wall stops being between two, to the last bits of a leg's length. */
    private static final int HALVINGS = 60;

    /**
     * {@code legs}, which lead to the target's middle, up to the first point that is near enough with no wall between;
     * all of them if there is none.
     */
    List<Position> cut(List<Position> legs) {
        List<Position> cut = new ArrayList<>();
        Position at = walker.position();
        for (Position end : legs) {
            Optional<Position> stop = firstNear(new Segment(at, end));
            cut.add(stop.orElse(end));
            if (stop.isPresent()) {
                break;
            }
            at = end;
        }
        return cut;
    }

    /** The first point of {@code leg} that is near enough with no wall between, if it has one. */
    private Optional<Position> firstNear(Segment leg) {
        double share = entering(leg);
        double last = 1.0 - entering(leg.reversed());
        while (share <= last) {
            Position place = leg.along(share);
            Optional<Entity> wall = walker.wallBetween(place, target);
            if (wall.isEmpty()) {
                return Optional.of(place);
            }
            share = past(wall.get(), leg, share, last);
        }
        return Optional.empty();
    }

    /** How far along {@code leg}, as a share of it, it first is near enough; infinity when it never is. */
    private double entering(Segment leg) {
        double keep = walker.radius() + target.radius() + gap;
        return leg.from().distanceTo(target.position()) <= keep ? 0.0
                : new Sweep(leg.from(), leg.from().vectorTo(leg.to()), keep).circle(target.position());
    }

    /**
     * Where along {@code leg} {@code wall}, between the two at {@code share}, isn't any more; infinity when it is still
     * at {@code last}. A wall is convex, so it is between them on one stretch of a leg only.
     */
    private double past(Entity wall, Segment leg, double share, double last) {
        if (isBetween(wall, leg.along(last))) {
            return Double.POSITIVE_INFINITY;
        }
        double behind = share;
        double clear = last;
        for (int i = 0; i < HALVINGS; i++) {
            double middle = (behind + clear) / 2;
            if (isBetween(wall, leg.along(middle))) {
                behind = middle;
            } else {
                clear = middle;
            }
        }
        return clear;
    }

    private boolean isBetween(Entity wall, Position place) {
        return wall.shape().contact(place, place.vectorTo(target.position()), 0.0) < 1.0;
    }
}
