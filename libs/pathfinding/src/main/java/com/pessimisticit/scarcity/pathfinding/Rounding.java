package com.pessimisticit.scarcity.pathfinding;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.List;

/**
 * A path round circles made into legs a disc can take: each corner the path turns round is a
 * circle of its clearance, the legs run along the tangents from one circle (or point) to the next,
 * and the arc round each circle is a few points on a polygon just outside it, at most 45° apart,
 * so every leg keeps the clearance from the corner. Where two circles leave no tangent (a gap
 * between the mover's diameter and its clearance), their radii shrink to fit.
 */
final class Rounding {

    /**
     * A corner to go round, on {@code side} of the path, at {@code radius}; radius 0 and side {@code NONE} for a point.
     */
    record Circle(Position centre, Side side, double radius) {

        static Circle point(Position position) {
            return new Circle(position, Side.NONE, 0.0);
        }

        static Circle of(Funnel.Bend bend) {
            return bend.corner() != null && bend.clearance() > 0.0
                    ? new Circle(bend.corner(), bend.side(), bend.clearance()) : point(bend.at());
        }

        Circle withRadius(double newRadius) {
            return new Circle(centre, side, newRadius);
        }

        /**
         * Adds to {@code points} those round this circle, outside it, from {@code from} to {@code to} on its side;
         * false (and no points) when that is more than half a turn: the path turns the other way there.
         */
        boolean arc(Position from, Position to, List<Position> points) {
            double fromAngle = Math.atan2(from.y() - centre.y(), from.x() - centre.x());
            double toAngle = Math.atan2(to.y() - centre.y(), to.x() - centre.x());
            double sweep = normal(side == Side.LEFT ? toAngle - fromAngle : fromAngle - toAngle);
            if (sweep < TINY || sweep > 2 * Math.PI - TINY) {
                points.add(from);
                return true;
            }
            if (sweep > Math.PI) {
                return false;
            }
            int segments = (int) Math.ceil(sweep / MOST);
            double half = sweep / (2 * segments);
            double out = radius / Math.cos(half);
            for (int j = 1; j <= segments; j++) {
                double angle = fromAngle + side.sign() * (2 * j - 1) * half;
                points.add(new Position(centre.x() + out * Math.cos(angle), centre.y() + out * Math.sin(angle)));
            }
            return true;
        }

        private static double normal(double angle) {
            double remainder = angle % (2 * Math.PI);
            return remainder < 0 ? remainder + 2 * Math.PI : remainder;
        }

        /** The tangent from this circle to {@code next} that has each centre on its side: its two touching points. */
        Tangent tangentTo(Circle next) {
            Position c1 = centre;
            Position c2 = next.centre;
            double dx = c2.x() - c1.x();
            double dy = c2.y() - c1.y();
            double distance = Math.hypot(dx, dy);
            if (distance == 0.0) {
                return new Tangent(c1, c2);
            }
            double k = next.offset() - offset();
            double lambda = Math.sqrt(Math.max(0.0, distance * distance - k * k));
            double ux = (lambda * dx + k * dy) / (distance * distance);
            double uy = (lambda * dy - k * dx) / (distance * distance);
            double norm = Math.hypot(ux, uy);
            ux /= norm;
            uy /= norm;
            // Left of u is (-uy, ux); a touching point is the centre less the offset of it.
            return new Tangent(new Position(c1.x() + offset() * uy, c1.y() - offset() * ux),
                    new Position(c2.x() + next.offset() * uy, c2.y() - next.offset() * ux));
        }

        /** How far the centre is to the left of the path. */
        double offset() {
            return side.sign() * radius;
        }
    }

    /** Where a tangent leaves one circle and arrives at the next. */
    record Tangent(Position leave, Position arrive) {
    }

    /**
     * The waypoints after the start, each with the index of the circle it goes round (or is), and
     * the circles whose arc turned back on itself: the path doesn't need them.
     */
    record Rounded(List<Position> points, List<Integer> owners, List<Integer> backward) {
    }

    /** What fits is left this much room, so a tangent exists. */
    private static final double FIT = 0.999;
    private static final double MOST = Math.PI / 4;
    private static final double TINY = 1e-9;

    /** The path's circles in order, their radii fitted. */
    private final Circle[] circles;

    /** The path round {@code given}, the first the start and the last the goal. */
    Rounding(List<Circle> given) {
        this.circles = given.toArray(Circle[]::new);
        fit();
        fit();
    }

    /** The legs round the circles. */
    Rounded round() {
        int size = circles.length;
        Position[] leave = new Position[size];
        Position[] arrive = new Position[size];
        for (int i = 0; i + 1 < size; i++) {
            Tangent tangent = circles[i].tangentTo(circles[i + 1]);
            leave[i] = tangent.leave();
            arrive[i + 1] = tangent.arrive();
        }
        List<Position> points = new ArrayList<>();
        List<Integer> owners = new ArrayList<>();
        List<Integer> backward = new ArrayList<>();
        for (int i = 1; i < size; i++) {
            int before = points.size();
            if (circles[i].radius() == 0.0) {
                points.add(circles[i].centre());
            } else if (!circles[i].arc(arrive[i], leave[i], points)) {
                backward.add(i);
            }
            for (int k = before; k < points.size(); k++) {
                owners.add(i);
            }
        }
        return new Rounded(points, owners, backward);
    }

    /** Shrinks the radii of neighbouring circles that leave no tangent between them. */
    private void fit() {
        for (int i = 0; i + 1 < circles.length; i++) {
            Circle first = circles[i];
            Circle second = circles[i + 1];
            double distance = first.centre().distanceTo(second.centre()) * FIT;
            if (Math.abs(second.offset() - first.offset()) <= distance) {
                continue;
            }
            if (first.side() != second.side() && first.side() != Side.NONE && second.side() != Side.NONE) {
                circles[i] = first.withRadius(Math.min(first.radius(), distance / 2));
                circles[i + 1] = second.withRadius(Math.min(second.radius(), distance / 2));
            } else if (first.radius() > second.radius()) {
                circles[i] = first.withRadius(second.radius() + distance);
            } else {
                circles[i + 1] = second.withRadius(first.radius() + distance);
            }
        }
    }
}
