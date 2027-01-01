package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.combat.Arms;
import com.pessimisticit.scarcity.pathfinding.Pathfinder;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Fixed;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.RayCast;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Where {@code self} can stand to strike {@code target}: round it, where the gap between them is half {@code self}'s
 * reach, so in reach, with room for the target to move a little; and, with all of those taken, near the end of its
 * reach, behind those in front. A place is taken where its body would touch another creature.
 */
record Stand(Entity self, Entity target) {

    /** Where round its target it stands with creatures or not: turns from the straight way there, nearest first. */
    private static final double[] TURNS = {0.0, Math.PI / 4, -Math.PI / 4, Math.PI / 2, -Math.PI / 2,
        3 * Math.PI / 4, -3 * Math.PI / 4, Math.PI};
    /** How many places evenly round its target are looked at, besides those right beside a creature. */
    private static final int EVENLY = 16;
    /** How much of its reach is between the two in a place of the outer row. */
    private static final double OUTER = 0.9;
    /** The gap a place keeps to other creatures: as much as a way keeps from them. */
    private static final double GAP = Pathfinder.MARGIN;
    /** More than {@link #GAP} beside a creature, so that rounding doesn't make the place taken. */
    private static final double SPARE = 1e-3;

    /**
     * The first point, from the straight way there round, with no wall in the way of its body to the target; whoever
     * stands there.
     */
    Position clearOf(AreaView areaView) {
        return DoubleStream.of(TURNS).mapToObj(this::point)
                .filter(point -> open(areaView, point))
                .findFirst()
                .orElseGet(() -> point(0.0));
    }

    /** The point {@code turn} radians round the target from the line to {@code self}. */
    Position point(double turn) {
        Position from = target.position();
        return from.toward(turn + from.angleTo(self.position()), near());
    }

    /**
     * The places no creature takes and no wall shuts off, those of the inner row first, each row by how far the way
     * round the target to them is.
     */
    Stream<Position> free(AreaView areaView) {
        List<Entity> others = others(areaView);
        return Stream.of(near(), far())
                .flatMap(radius -> angles(areaView, radius, others)
                        .mapToObj(angle -> target.position().toward(angle, radius))
                        .filter(point -> fits(areaView, point, others))
                        .sorted(Comparator.comparingDouble(this::wayRound)))
                .filter(point -> open(areaView, point));
    }

    /** How far from the target's centre its own is in a place of the inner row. */
    double near() {
        return self.radius() + target.radius() + new Arms(self).reach() / 2;
    }

    private double far() {
        return self.radius() + target.radius() + new Arms(self).reach() * OUTER;
    }

    /** The creatures that may be in its way or take a place: all but itself and its target. */
    List<Entity> others(AreaView areaView) {
        List<Entity> others = new ArrayList<>();
        areaView.entities().forEach((id, entity) -> {
            if (creature(entity) && !id.equals(self.id()) && !id.equals(target.id())) {
                others.add(entity);
            }
        });
        return others;
    }

    /** Whether {@code entity} is in a mover's way as a creature is, and no wall is. */
    private static boolean creature(Entity entity) {
        return entity.shape() != null && !entity.overlap() && !(entity instanceof Fixed);
    }

    private boolean open(AreaView areaView, Position point) {
        return new RayCast(areaView)
                .wallBetween(target, self.withPosition(point), areaView.area().wallRadius(self))
                .isEmpty();
    }

    /**
     * The directions from the target looked at {@code radius} from it: the straight way, {@link #EVENLY} round, and
     * both sides of whoever takes a part of that circle, so that creatures can stand shoulder to shoulder. All but the
     * first are the same wherever {@code self} is, or a place could be seen from one spot and not from the next.
     */
    private DoubleStream angles(AreaView areaView, double radius, List<Entity> others) {
        DoubleStream straight = DoubleStream.of(target.position().angleTo(self.position()));
        DoubleStream evenly = IntStream.range(0, EVENLY).mapToDouble(nth -> nth * 2 * Math.PI / EVENLY);
        DoubleStream beside = others.stream().flatMapToDouble(other -> beside(areaView, radius, other));
        return DoubleStream.concat(straight, DoubleStream.concat(evenly, beside));
    }

    private DoubleStream beside(AreaView areaView, double radius, Entity other) {
        double distance = target.position().distanceTo(other.position());
        double need = apart(areaView, other) + SPARE;
        double cos = (radius * radius + distance * distance - need * need) / (2 * radius * distance);
        if (!(cos > -1.0 && cos < 1.0)) {
            return DoubleStream.empty();
        }
        double at = target.position().angleTo(other.position());
        double half = Math.acos(cos);
        return DoubleStream.of(at - half, at + half);
    }

    /** How far apart the centres of {@code self} and {@code other} are at least, in a free place. */
    private double apart(AreaView areaView, Entity other) {
        return other.shape().contactDistance(areaView.area().radiusBetween(self, other) + GAP);
    }

    /** Whether {@code self} at {@code point} would keep clear of every creature but its target. */
    boolean fits(AreaView areaView, Position point) {
        return fits(areaView, point, others(areaView));
    }

    private boolean fits(AreaView areaView, Position point, List<Entity> others) {
        return others.stream().allMatch(other -> point.distanceTo(other.position()) >= apart(areaView, other));
    }

    /** How far it is from {@code self} to {@code point} without going through the circle of the inner row. */
    private double wayRound(Position point) {
        double from = target.position().distanceTo(self.position());
        double to = target.position().distanceTo(point);
        double circle = Math.min(near(), Math.min(from, to));
        double turn = Math.abs(Math.IEEEremainder(
                target.position().angleTo(point) - target.position().angleTo(self.position()), 2 * Math.PI));
        double arc = turn - Math.acos(circle / from) - Math.acos(circle / to);
        if (arc <= 0.0) {
            return self.position().distanceTo(point);
        }
        return Math.sqrt(from * from - circle * circle) + Math.sqrt(to * to - circle * circle) + circle * arc;
    }
}
