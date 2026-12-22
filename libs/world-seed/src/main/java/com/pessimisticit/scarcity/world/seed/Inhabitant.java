package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Resource;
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
}
