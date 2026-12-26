package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Resource;
import com.pessimisticit.scarcity.world.model.Turn;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A mob a level is made with (#1507): the {@code creature}, which wears and wields what it does of its {@code items},
 * and those items, with their ids.
 */
public record Inhabitant(Creature creature, List<Item> items) {

    public Inhabitant {
        items = List.copyOf(items);
    }

    /** It with the id {@code id}. */
    public Inhabitant withId(String id) {
        return new Inhabitant((Creature) creature.<Creature>withId(id), items);
    }

    /** Creates its items in {@code store}, once the creature is there. */
    public void storeItems(ResourceStore store) {
        if (!items.isEmpty()) {
            store.applyChildren(creature.id(), List.<Resource>copyOf(items), List.of(), null);
        }
    }

    /**
     * {@code area}, depth 0's, as a game begins, with it up and the {@code mobs} pending: all idle since 0, so in the
     * order of their ids.
     */
    Area beginsWith(Area area, List<Inhabitant> mobs) {
        List<Turn> queue = new ArrayList<>(List.of(new Turn(creature.id(), creature.controller(), 0.0)));
        mobs.stream().map(Inhabitant::creature).sorted(Comparator.comparing(Entity::id))
                .forEach(mob -> queue.add(new Turn(mob.id(), mob.controller(), 0.0)));
        return area.withQueue(queue);
    }
}
