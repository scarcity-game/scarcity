package com.pessimisticit.scarcity.world.model;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Item prototypes, in {@code prototypes/items/<name>.json}: a namespace apart from the entities'
 * ({@link Prototypes}), so a flying {@code pebble} entity and a {@code pebble} item can share a name. A weapon's or
 * armour's name behind a {@link Quality} ({@code fine-longsword}) is that prototype made with the quality, not a file.
 */
public final class ItemPrototypes {

    private static final Map<String, Item> LOADED = new ConcurrentHashMap<>();

    private ItemPrototypes() {
    }

    public static Item get(String prototype) {
        Check.text(prototype, "prototype");
        return LOADED.computeIfAbsent(prototype, ItemPrototypes::load);
    }

    /** A plain prototype's file, or the plain prototype of a quality's name made with it ({@link Quality}). */
    private static Item load(String prototype) {
        Optional<Quality> quality = Quality.of(prototype);
        if (quality.isPresent()) {
            return read(Quality.baseOf(prototype)).withQuality(quality.get());
        }
        return read(prototype);
    }

    private static Item read(String prototype) {
        return PrototypeFiles.read(ItemPrototypes.class, "/prototypes/items/" + prototype + ".json",
                "item prototype", prototype, Item.class, Item::prototype);
    }
}
