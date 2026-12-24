package com.pessimisticit.scarcity.hunting;

import com.pessimisticit.scarcity.world.model.Position;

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
}
