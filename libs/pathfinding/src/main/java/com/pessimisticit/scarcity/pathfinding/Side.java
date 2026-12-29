package com.pessimisticit.scarcity.pathfinding;

/** Which side of a path a corner it turns round is on; {@code NONE} of a point it goes through. */
enum Side {
    LEFT(1), RIGHT(-1), NONE(0);

    private final int sign;

    Side(int sign) {
        this.sign = sign;
    }

    /** 1 to the left, as an angle grows; -1 to the right; 0 for neither. */
    int sign() {
        return sign;
    }
}
