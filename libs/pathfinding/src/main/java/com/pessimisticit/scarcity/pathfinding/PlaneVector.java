package com.pessimisticit.scarcity.pathfinding;

/** A direction or offset in the plane: the pair of components the geometry here passes around. */
record PlaneVector(double x, double y) {

    /** The dot product of this and {@code other}. */
    double dot(PlaneVector other) {
        return x * other.x + y * other.y;
    }
}
