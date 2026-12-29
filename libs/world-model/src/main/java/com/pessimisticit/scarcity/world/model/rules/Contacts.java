package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Shape;
import com.pessimisticit.scarcity.world.model.Sweep;
import com.pessimisticit.scarcity.world.model.Vector;
import java.util.Map;

/**
 * The exact time an entity moving in a straight line first touches another entity, a wall among
 * them (docs/actions.md, "Interruption"). The mover is a circle: its {@code radius} (0 if it has
 * none) keeps it that far from the shape ({@link Shape}) of every entity that doesn't
 * {@code overlap}, whatever that shape is. A body wider than the area's {@code passage} keeps only that far from
 * walls and other fixed entities ({@link Area#wallRadius}). Both may be moving, each at its own constant
 * velocity.
 */
public record Contacts(AreaView areaView, Map<String, Motion> motions) {

    /** Distance within which two edges count as touching, and a contact at the end of a path as not early. */
    public static final double TOUCH = Sweep.TOUCH;

    /**
     * Two this near to the distance they were to stop at, in metres, are at it: what happens at the very time they get
     * there may find them there before their own event does.
     */
    private static final double EDGE = 1e-7;

    /** With everything but the mover standing still. */
    public Contacts(AreaView areaView) {
        this(areaView, Map.of());
    }

    /**
     * The first contact: {@code time} from now, and the {@code other} entity. Infinity, and no
     * {@code other} (null), when there is none.
     */
    public record Contact(double time, String other) {
    }

    /**
     * The first contact of the entity {@code id}, moving by {@code motion}, with another entity
     * (moving by its entry in {@code motions}, else standing still). Of equal times the entity with
     * the lower id. A mover that {@code overlap}s touches nothing. Time 0 is a mover that already touches what it moves
     * toward.
     */
    public Contact first(String id, Motion motion) {
        Entity mover = areaView.peek(id);
        Contact nearest = new Contact(Double.POSITIVE_INFINITY, null);
        if (!mover.overlap()) {
            for (Map.Entry<String, Entity> entry : areaView.entities().entrySet()) {
                Entity otherEntity = entry.getValue();
                Shape shape = otherEntity.shape();
                if (shape == null || otherEntity.overlap() || entry.getKey().equals(id)) {
                    continue;
                }
                Motion other = motions.getOrDefault(entry.getKey(), Motion.STILL);
                double contactTime = shape.contact(mover.position(), motion.velocity().minus(other.velocity()),
                        areaView.area().radiusBetween(mover, otherEntity));
                if (contactTime < nearest.time()) {
                    nearest = new Contact(contactTime, entry.getKey());
                }
            }
        }
        return nearest;
    }

    /**
     * How long until the entity {@code id}, moving by {@code motion}, has come as near as it is to stop
     * ({@link Motion#upTo}): 0 when it is just there. Infinity when it isn't to stop, or never comes that near; when a
     * wall is between the two then; when the other isn't there any more; and when it is nearer already, as only
     * coming from outside counts.
     *
     * @param underWay whether it has moved already: one that starts just there goes on
     */
    public double nearing(String id, Motion motion, boolean underWay) {
        UpTo upTo = motion.upTo();
        if (upTo == null || !areaView.exists(upTo.entity()) || areaView.peek(upTo.entity()).shape() == null) {
            return Double.POSITIVE_INFINITY;
        }
        Entity mover = areaView.peek(id);
        Entity other = areaView.peek(upTo.entity());
        Vector velocity = motions.getOrDefault(upTo.entity(), Motion.STILL).velocity();
        Vector closing = motion.velocity().minus(velocity);
        double reach = (mover.radius() == null ? 0.0 : mover.radius()) + upTo.gap();
        double time = other.shape().contact(mover.position(), closing, reach);
        if (time == 0.0 && !(underWay && other.shape().contact(mover.position(), closing, reach - EDGE) > 0.0)) {
            return Double.POSITIVE_INFINITY;
        }
        return time == Double.POSITIVE_INFINITY || isWalledOff(mover.withPosition(mover.position()
                .plus(motion.velocity(), time)), other.withPosition(other.position().plus(velocity, time)))
                ? Double.POSITIVE_INFINITY : time;
    }

    private boolean isWalledOff(Entity mover, Entity other) {
        return new RayCast(areaView).wallBetween(mover, other, 0.0).isPresent();
    }
}
