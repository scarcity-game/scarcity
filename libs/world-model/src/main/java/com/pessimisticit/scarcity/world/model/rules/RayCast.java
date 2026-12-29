package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Fixed;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Shape;
import com.pessimisticit.scarcity.world.model.Vector;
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
public record RayCast(AreaView areaView) {

    /** Where the line stops: {@code t} along it, and the entity met there. */
    public record Hit(double t, String entity) {
    }

    /**
     * The first obstacle from {@code from} along {@code way}, ignoring the entity {@code ignore}. Of two entities met
     * at the same {@code t}, the lower id.
     *
     * @throws IllegalStateException if it meets nothing: the area isn't enclosed
     */
    public Hit first(Position from, Vector way, double clearance, String ignore) {
        return nearest(from, way, clearance, ignore).orElseThrow(() -> new IllegalStateException(
                "a line from " + from + " along " + way + " meets nothing: area " + areaView.areaId()
                        + " isn't enclosed by walls (docs/areas.md, \"Walls\")"));
    }

    /** Whether nothing but {@code ignore} is met on the way from {@code from} to {@code to}, its end included. */
    boolean open(Position from, Position to, double clearance, String ignore) {
        return nearest(from, from.vectorTo(to), clearance, ignore).filter(hit -> hit.t() <= 1.0).isEmpty();
    }

    private Optional<Hit> nearest(Position from, Vector way, double clearance, String ignore) {
        Hit nearest = new Hit(Double.POSITIVE_INFINITY, null);
        for (Map.Entry<String, Entity> entry : areaView.entities().entrySet()) {
            Entity obstacle = entry.getValue();
            Shape shape = obstacle.shape();
            if (shape == null || obstacle.overlap() || entry.getKey().equals(ignore)) {
                continue;
            }
            double contactT = shape.contact(from, way, clearance);
            if (contactT < nearest.t()) {
                nearest = new Hit(contactT, entry.getKey());
            }
        }
        return nearest.entity() == null ? Optional.empty() : Optional.of(nearest);
    }

    /**
     * The first wall by id, or other fixed obstacle (a pillar), that a disc of radius {@code clearance} meets going
     * straight from {@code first}'s centre to {@code second}'s; empty when the way is open. Creatures don't count, nor
     * do the two themselves.
     */
    public Optional<String> wallBetween(Entity first, Entity second, double clearance) {
        Position from = first.position();
        Vector way = from.vectorTo(second.position());
        return areaView.entities().entrySet().stream()
                .filter(entry -> entry.getValue() instanceof Fixed fixed && !fixed.overlap() && fixed.shape() != null)
                .filter(entry -> !entry.getKey().equals(first.id()) && !entry.getKey().equals(second.id()))
                .filter(entry -> entry.getValue().shape().contact(from, way, clearance) < 1.0)
                .map(Map.Entry::getKey).findFirst();
    }
}
