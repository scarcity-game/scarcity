package com.pessimisticit.scarcity.world.model;

import java.util.List;

/**
 * A moving point: at {@code position} at time 0, moving by {@code velocity} per unit of time, relative to a
 * shape. It says when the point first comes within a distance ({@code reach}) of the shape: the geometry that
 * contacts and line casts share (docs/areas.md, "Shapes"). A point already within {@code reach} (or within
 * {@link #TOUCH} of it) meets the shape at 0 if it is closing on it, and never if it is not, so a mover that starts
 * touching or overlapping can move out. Infinity when they never meet.
 */
public record Sweep(Position position, Vector velocity, double reach) {

    /** Distance within which two edges count as touching. */
    public static final double TOUCH = 1e-9;

    /** The first time it comes within {@code reach} of {@code centre}: a quadratic in time. */
    public double circle(Position centre) {
        double dx = position.x() - centre.x();
        double dy = position.y() - centre.y();
        double closing = dx * velocity.dx() + dy * velocity.dy();
        if (Math.hypot(dx, dy) <= reach + TOUCH) {
            return closing < 0.0 ? 0.0 : Double.POSITIVE_INFINITY;
        }
        double speed2 = velocity.dot(velocity);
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
        ConvexOutline outline = new ConvexOutline(vertices);
        Nearest near = nearest(outline);
        if (near.distance() <= reach + TOUCH) {
            return near.away().dot(velocity) < 0.0 ? 0.0 : Double.POSITIVE_INFINITY;
        }
        double minTime = Double.POSITIVE_INFINITY;
        for (int i = 0; i < vertices.size(); i++) {
            minTime = Math.min(minTime, edge(outline.edge(i)));
            minTime = Math.min(minTime, circle(vertices.get(i)));
        }
        return minTime;
    }

    /**
     * The distance from the point to the polygon (0 inside it), and the direction away from it: from
     * the nearest boundary point to the point outside, the outward normal of the nearest edge inside.
     */
    private record Nearest(double distance, Vector away) {
    }

    private Nearest nearest(ConvexOutline outline) {
        Nearest outside = new Nearest(Double.POSITIVE_INFINITY, Vector.ZERO);
        Nearest inside = new Nearest(0.0, Vector.ZERO);
        double depth = Double.NEGATIVE_INFINITY;
        boolean in = true;
        for (int i = 0; i < outline.vertices().size(); i++) {
            Segment edge = outline.edge(i);
            Position currentVertex = edge.from();
            Position nextVertex = edge.to();
            double len = Math.hypot(nextVertex.x() - currentVertex.x(), nextVertex.y() - currentVertex.y());
            double nx = (nextVertex.y() - currentVertex.y()) / len;
            double ny = -(nextVertex.x() - currentVertex.x()) / len;
            double side = (position.x() - currentVertex.x()) * nx + (position.y() - currentVertex.y()) * ny;
            in &= side <= 0.0;
            if (side > depth) {
                depth = side;
                inside = new Nearest(0.0, new Vector(nx, ny));
            }
            Nearest toEdge = nearest(edge);
            if (toEdge.distance() < outside.distance()) {
                outside = toEdge;
            }
        }
        return in ? inside : outside;
    }

    /** The distance from the point to {@code segment}, and the unit direction from it to the point. */
    private Nearest nearest(Segment segment) {
        Position near = segment.nearest(position);
        Vector away = near.vectorTo(position);
        double distance = away.length();
        return distance == 0.0 ? new Nearest(0.0, Vector.ZERO) : new Nearest(distance, away.over(distance));
    }

    /**
     * When the point reaches {@code edge}'s line moved out by {@code reach}, if that point is within the edge's span;
     * infinity if it isn't, or if the point isn't moving toward the edge.
     */
    private double edge(Segment edge) {
        Position from = edge.from();
        Position to = edge.to();
        double len = Math.hypot(to.x() - from.x(), to.y() - from.y());
        double ex = (to.x() - from.x()) / len;
        double ey = (to.y() - from.y()) / len;
        double toward = -(velocity.dx() * ey - velocity.dy() * ex);
        double out = (position.x() - from.x()) * ey - (position.y() - from.y()) * ex;
        if (toward <= 0.0 || out < reach) {
            return Double.POSITIVE_INFINITY;
        }
        double time = (out - reach) / toward;
        Position at = position.plus(velocity, time);
        double along = (at.x() - from.x()) * ex + (at.y() - from.y()) * ey;
        return along >= 0.0 && along <= len ? time : Double.POSITIVE_INFINITY;
    }
}
