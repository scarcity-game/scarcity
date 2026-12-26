package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;

/** A side of a box from (0, 0): the line {@code x = at} or {@code y = at}, and which half-plane of it the box is in. */
enum BoxSide {

    LEFT(true, true),
    RIGHT(true, false),
    BOTTOM(false, true),
    TOP(false, false);

    /** Whether the side is a line of constant x. */
    private final boolean vertical;
    /** Whether the box holds the coordinates at least the side's, not at most. */
    private final boolean lower;

    BoxSide(boolean vertical, boolean lower) {
        this.vertical = vertical;
        this.lower = lower;
    }

    /** Whether {@code position} is on the box's side of this side at {@code at}, or on it. */
    boolean holds(Position position, double at) {
        double coord = vertical ? position.x() : position.y();
        return lower ? coord >= at : coord <= at;
    }

    /**
     * Where the segment crosses this side at {@code at}, from its lower end (by x, then y), the side's coordinate
     * exact.
     */
    Position crossing(Position positionA, Position positionB, double at) {
        boolean aFirst = positionA.x() < positionB.x()
                || positionA.x() == positionB.x() && positionA.y() < positionB.y();
        Position from = aFirst ? positionA : positionB;
        Position to = aFirst ? positionB : positionA;
        if (vertical) {
            double fraction = (at - from.x()) / (to.x() - from.x());
            return new Position(at, from.y() + fraction * (to.y() - from.y()));
        }
        double fraction = (at - from.y()) / (to.y() - from.y());
        return new Position(from.x() + fraction * (to.x() - from.x()), at);
    }
}
