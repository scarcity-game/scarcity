package com.pessimisticit.scarcity.world.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every item class's prototype, by prototype name (docs/items.md, "Items and stashes"): a namespace apart from
 * the entities' ({@link Prototypes}), so a flying {@code pebble} entity and a {@code pebble} item can share a name.
 * Each prototype is its class's blank, checked.
 */
public final class ItemPrototypes {

    private static final ItemPrototypes STANDARD = new ItemPrototypes(Content.get().items());

    private final Map<String, Item> byName;

    private ItemPrototypes(List<Item> items) {
        Map<String, Item> found = new LinkedHashMap<>();
        for (Item item : items) {
            item.validate();
            if (found.putIfAbsent(item.prototype(), item) != null) {
                throw new IllegalStateException("two item classes are " + item.prototype());
            }
        }
        this.byName = Collections.unmodifiableMap(found);
    }

    /** The prototypes of the game's {@link Content}. */
    public static ItemPrototypes standard() {
        return STANDARD;
    }

    /**
     * The prototype {@code prototype}.
     *
     * @throws IllegalArgumentException if no item class has it
     */
    public Item get(String prototype) {
        Check.of("prototype").text(prototype);
        Item item = byName.get(prototype);
        if (item == null) {
            throw new IllegalArgumentException("prototype: no item prototype '" + prototype + "'");
        }
        return item;
    }

    /** Every item class's prototype, by name. */
    public Map<String, Item> all() {
        return byName;
    }

    /** The class that reads a stored item of {@code prototype}. */
    Class<? extends Item> classOf(String prototype) {
        return get(prototype).getClass();
    }

}
