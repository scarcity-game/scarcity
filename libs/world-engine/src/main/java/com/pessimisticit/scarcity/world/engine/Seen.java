package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.Resource;
import java.util.Objects;

/**
 * One resource of a player's view of an area (docs/resources.md, "What a player sees"): an entity, item or cell as the
 * character last saw it.
 *
 * @param resource its state, {@link Resource#remembered()} when it is out of sight, and its version in the view
 * @param parent what holds it: the area, or an item's holder
 */
public record Seen(Resource resource, String parent) {

    public Seen {
        Objects.requireNonNull(resource, "resource");
        Objects.requireNonNull(parent, "parent");
    }

    boolean remembered() {
        return resource.remembered();
    }

    Seen remember() {
        return new Seen(resource.withRemembered(true), parent);
    }
}
