package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Fixed;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.stream.Stream;

/** Where someone who arrives in an area appears. */
record Placement(EffectContext effectContext) {

    static final int TRIES = 8;
    static final double MARGIN = 0.05;

    /**
     * Where {@code arriving} appears at {@code at}: there, or, when a creature's body is in the way, the first of
     * {@link #TRIES} points round it, just clear of the widest such body, with no other body in the way and no wall
     * before it. With none free it is {@code at} all the same: two bodies that overlap can move apart. Draws nothing.
     */
    Position beside(Entity arriving, Position at) {
        if (arriving.overlap() || arriving.radius() == null) {
            return at;
        }
        double widest = bodies(arriving, at).mapToDouble(Entity::radius).max().orElse(0.0);
        if (widest == 0.0) {
            return at;
        }
        double distance = widest + arriving.radius() + MARGIN;
        double wallRadius = effectContext.area().wallRadius(arriving);
        for (int i = 0; i < TRIES; i++) {
            double angle = 2 * Math.PI * i / TRIES;
            Position spot = at.toward(angle, distance);
            if (bodies(arriving, spot).findAny().isEmpty() && new RayCast(effectContext)
                    .wallBetween(arriving.withPosition(at), arriving.withPosition(spot), wallRadius)
                    .isEmpty()) {
                return spot;
            }
        }
        return at;
    }

    /** The creatures whose bodies {@code arriving} would overlap at {@code spot}. */
    private Stream<Entity> bodies(Entity arriving, Position spot) {
        return effectContext.entities().values().stream()
                .filter(entity -> !(entity instanceof Fixed) && !entity.overlap() && entity.radius() != null)
                .filter(entity -> entity.position().distanceTo(spot) < entity.radius() + arriving.radius());
    }
}
