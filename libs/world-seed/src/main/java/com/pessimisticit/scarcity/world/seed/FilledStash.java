package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Resource;
import com.pessimisticit.scarcity.world.model.Stash;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A stash an area is made with: the {@code stash}, with the mass and radius of its {@code items}, which have their ids.
 */
public record FilledStash(Entity stash, List<Item> items) {

    public FilledStash {
        items = List.copyOf(items);
    }

    /** The stash of {@code items} at {@code position}, without an id. */
    static FilledStash at(Position position, List<Item> items) {
        Map<String, Item> byId = new LinkedHashMap<>();
        items.forEach(item -> byId.put(item.id(), item));
        return new FilledStash(Stash.at(position).holding(byId), items);
    }

    /** It with the id {@code id}. */
    public FilledStash withId(String id) {
        return new FilledStash(stash.withId(id), items);
    }

    /** Creates its items in {@code store}, once the stash is there. */
    public void storeItems(ResourceStore store) {
        store.applyChildren(stash.id(), List.<Resource>copyOf(items), List.of(), null);
    }
}
