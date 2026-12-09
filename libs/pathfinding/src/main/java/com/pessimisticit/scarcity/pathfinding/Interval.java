package com.pessimisticit.scarcity.pathfinding;

/** A stretch {@code [start, end]} of a line, as distances along it; empty when {@code end < start}. */
public record Interval(double start, double end) {
}
