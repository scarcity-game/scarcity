package com.pessimisticit.scarcity.world.model;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Item prototypes, in {@code prototypes/items/<name>.json}: a namespace apart from the entities'
 * ({@link Prototypes}), so a flying {@code pebble} entity and a {@code pebble} item can share a name.
 */
public final class ItemPrototypes {

    private static final Map<String, Item> LOADED = new ConcurrentHashMap<>();

    private ItemPrototypes() {
    }

    public static Item get(String prototype) {
        Check.text(prototype, "prototype");
        return LOADED.computeIfAbsent(prototype, ItemPrototypes::load);
    }

    private static Item load(String prototype) {
        return PrototypeFiles.read(ItemPrototypes.class, "/prototypes/items/" + prototype + ".json",
                "item prototype", prototype, Item.class, Item::prototype);
    }
}
