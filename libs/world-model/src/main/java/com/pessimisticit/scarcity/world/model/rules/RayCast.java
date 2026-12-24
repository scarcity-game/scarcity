package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Fixed;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Shape;
import java.util.Map;
import java.util.Optional;

/**
 * The line cast that {@code line-attack} and {@code step} share: from a
 * point along a unit direction to the first thing it meets: the edge of an
 * obstacle (an entity that doesn't {@code overlap}, whatever its
 * {@link Shape}, a wall among them). A mover with a {@code clearance} (its
 * own radius) keeps that far from it. In an enclosed area every line meets
 * a wall.
 */
public final class RayCast {

    private RayCast() {
    }

    /** Where the line stops: {@code t} along it, and the entity met there. */
    public record Hit(double t, String entity) {
    }

    /**
     * The first obstacle along {@code from + t * (dx, dy)}, {@code t >= 0},
     * ignoring the entity {@code ignore}. Of two entities met at the same
     * {@code t}, the lower id.
     *
     * @throws IllegalStateException if it meets nothing: the area isn't enclosed
     */
    public static Hit first(AreaView view, Position from, double dx, double dy, double clearance, String ignore) {
        Hit nearest = new Hit(Double.POSITIVE_INFINITY, null);
        for (Map.Entry<String, Entity> e : view.entities().entrySet()) {
            Entity entity = e.getValue();
            Shape shape = entity.shape();
            if (shape == null || entity.overlap() || e.getKey().equals(ignore)) {
                continue;
            }
            double contactT = shape.contact(from, dx, dy, clearance);
            if (contactT < nearest.t()) {
                nearest = new Hit(contactT, e.getKey());
            }
        }
        if (nearest.entity() == null) {
            throw new IllegalStateException("a line from " + from + " along (" + dx + ", " + dy
                    + ") meets nothing: area " + view.areaId() + " isn't enclosed by walls (docs/resources.md, \"Walls\")");
        }
        return nearest;
    }

    /**
     * The first wall by id, or other fixed obstacle (a pillar), that a disc of radius {@code clearance} meets going
     * straight from {@code first}'s centre to {@code second}'s; empty when the way is open. Creatures don't count, nor
     * do the two themselves.
     */
    public static Optional<String> wallBetween(AreaView view, Entity first, Entity second, double clearance) {
        Position from = first.position();
        double dx = second.position().x() - from.x();
        double dy = second.position().y() - from.y();
        return view.entities().entrySet().stream()
                .filter(entry -> entry.getValue() instanceof Fixed fixed && !fixed.overlap() && fixed.shape() != null)
                .filter(entry -> !entry.getKey().equals(first.id()) && !entry.getKey().equals(second.id()))
                .filter(entry -> entry.getValue().shape().contact(from, dx, dy, clearance) < 1.0)
                .map(Map.Entry::getKey).findFirst();
    }

    public static Position along(Position from, double dx, double dy, double t) {
        return new Position(from.x() + t * dx, from.y() + t * dy);
    }
}
