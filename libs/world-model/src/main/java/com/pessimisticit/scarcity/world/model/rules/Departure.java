package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.util.List;
import java.util.Objects;

/**
 * An entity that left an area by stairs in an advance (docs/actions.md,
 * "Crossing areas"). The engine removed it from the area; the caller carries
 * it to the other area in the same transaction.
 *
 * @param entity the traveller as it left, idle
 * @param items what it carries, with their ids, equipped as they were
 * @param fromStairs the stairs it took, in the area it left
 * @param toStairs the paired stairs it arrives at; for a level that doesn't
 *     exist yet, the id those stairs are made with
 * @param toArea the area it arrives in, the one that holds {@code toStairs};
 *     for a level that doesn't exist yet, the id it is made with
 * @param made whether the level below is made for this crossing
 * @param time the game time it left at; the advance may have gone on after it ("Pursuit")
 */
public record Departure(Entity entity, List<Item> items, String fromStairs, String toStairs, String toArea,
        boolean made, double time) {

    public Departure {
        Objects.requireNonNull(entity, "entity");
        items = List.copyOf(items);
        ResourceKind.ENTITY.requireId(fromStairs);
        ResourceKind.ENTITY.requireId(toStairs);
        ResourceKind.AREA.requireId(toArea);
    }

    /** The entity as it arrives at {@code arrival}, on the clock of the area it goes to ({@link Entity#onClock}). */
    public Entity arriving(double arrival) {
        return entity.onClock(time, arrival);
    }
}
