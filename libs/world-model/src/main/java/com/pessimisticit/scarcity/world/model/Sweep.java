package com.pessimisticit.scarcity.world.model;

import java.util.List;

/**
 * A moving point: at {@code position} at time 0, moving by ({@code vx}, {@code vy}) per unit of time, relative to a
 * shape. It says when the point first comes within a distance ({@code reach}) of the shape: the geometry that
 * contacts and line casts share (docs/areas.md, "Shapes"). A point already within {@code reach} (or within
 * {@link #TOUCH} of it) meets the shape at 0 if it is closing on it, and never if it is not, so a mover that starts
 * touching or overlapping can move out. Infinity when they never meet.
 */
public record Sweep(Position position, double vx, double vy, double reach) {

    /** Distance within which two edges count as touching. */
    public static final double TOUCH = 1e-9;

    /** The first time it comes within {@code reach} of {@code centre}: a quadratic in time. */
    public double circle(Position centre) {
        double dx = position.x() - centre.x();
        double dy = position.y() - centre.y();
        double closing = dx * vx + dy * vy;
        if (Math.hypot(dx, dy) <= reach + TOUCH) {
            return closing < 0.0 ? 0.0 : Double.POSITIVE_INFINITY;
        }
        double speed2 = vx * vx + vy * vy;
        double disc = closing * closing - speed2 * (dx * dx + dy * dy - reach * reach);
        if (speed2 == 0.0 || closing >= 0.0 || disc < 0.0) {
            return Double.POSITIVE_INFINITY;
        }
        return (-closing - Math.sqrt(disc)) / speed2;
    }

    /**
     * The first time it comes within {@code reach} of the convex, counter-clockwise polygon
     * {@code vertices}: the earliest of each edge (a line moved out by {@code reach}, within the
     * edge's span) and each vertex (a circle of radius {@code reach}).
     */
    public double polygon(List<Position> vertices) {
        Nearest near = nearest(vertices);
        if (near.distance() <= reach + TOUCH) {
            return near.nx() * vx + near.ny() * vy < 0.0 ? 0.0 : Double.POSITIVE_INFINITY;
        }
        double minTime = Double.POSITIVE_INFINITY;
        int size = vertices.size();
        for (int i = 0; i < size; i++) {
            Position currentVertex = vertices.get(i);
            minTime = Math.min(minTime, edge(currentVertex, vertices.get((i + 1) % size)));
            minTime = Math.min(minTime, circle(currentVertex));
        }
        return minTime;
    }

    /**
     * The distance from the point to the polygon (0 inside it), and the direction away from it: from
     * the nearest boundary point to the point outside, the outward normal of the nearest edge inside.
     */
    private record Nearest(double distance, double nx, double ny) {
    }

    private Nearest nearest(List<Position> vertices) {
        Nearest outside = new Nearest(Double.POSITIVE_INFINITY, 0.0, 0.0);
        Nearest inside = new Nearest(0.0, 0.0, 0.0);
        double depth = Double.NEGATIVE_INFINITY;
        boolean in = true;
        int size = vertices.size();
        for (int i = 0; i < size; i++) {
            Position currentVertex = vertices.get(i);
            Position nextVertex = vertices.get((i + 1) % size);
            double len = Math.hypot(nextVertex.x() - currentVertex.x(), nextVertex.y() - currentVertex.y());
            double nx = (nextVertex.y() - currentVertex.y()) / len;
            double ny = -(nextVertex.x() - currentVertex.x()) / len;
            double side = (position.x() - currentVertex.x()) * nx + (position.y() - currentVertex.y()) * ny;
            in &= side <= 0.0;
            if (side > depth) {
                depth = side;
                inside = new Nearest(0.0, nx, ny);
            }
            Nearest toEdge = nearest(new Segment(currentVertex, nextVertex));
            if (toEdge.distance() < outside.distance()) {
                outside = toEdge;
            }
        }
        return in ? inside : outside;
    }

    /** The distance from the point to {@code segment}, and the unit direction from it to the point. */
    private Nearest nearest(Segment segment) {
        Position near = segment.nearest(position);
        double dx = position.x() - near.x();
        double dy = position.y() - near.y();
        double distance = Math.hypot(dx, dy);
        return distance == 0.0 ? new Nearest(0.0, 0.0, 0.0) : new Nearest(distance, dx / distance, dy / distance);
    }

    /**
     * When the point reaches the edge {@code from} to {@code to}'s line moved out by {@code reach}, if that point is
     * within the edge's span; infinity if it isn't, or if the point isn't moving toward the edge.
     */
    private double edge(Position from, Position to) {
        double len = Math.hypot(to.x() - from.x(), to.y() - from.y());
        double ex = (to.x() - from.x()) / len;
        double ey = (to.y() - from.y()) / len;
        double toward = -(vx * ey - vy * ex);
        double out = (position.x() - from.x()) * ey - (position.y() - from.y()) * ex;
        if (toward <= 0.0 || out < reach) {
            return Double.POSITIVE_INFINITY;
        }
        double time = (out - reach) / toward;
        double along = (position.x() + time * vx - from.x()) * ex + (position.y() + time * vy - from.y()) * ey;
        return along >= 0.0 && along <= len ? time : Double.POSITIVE_INFINITY;
    }
}
