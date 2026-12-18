package com.pessimisticit.scarcity.world.model;

import com.pessimisticit.scarcity.world.model.item.Items;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Every item class's prototype, by prototype name (docs/resources.md, "Items and stashes"): a namespace apart from
 * the entities' ({@link Prototypes}), so a flying {@code pebble} entity and a {@code pebble} item can share a name.
 * Each prototype is its class's blank, checked.
 */
public final class ItemPrototypes {

    private static final Map<String, Item> PROTOTYPES = load();

    private ItemPrototypes() {
    }

    /**
     * The prototype {@code prototype}.
     *
     * @throws IllegalArgumentException if no item class has it
     */
    public static Item get(String prototype) {
        Check.text(prototype, "prototype");
        Item item = PROTOTYPES.get(prototype);
        if (item == null) {
            throw new IllegalArgumentException("prototype: no item prototype '" + prototype + "'");
        }
        return item;
    }

    /** Every item class's prototype, by name. */
    public static Map<String, Item> all() {
        return PROTOTYPES;
    }

    /** The class that reads a stored item of {@code prototype}. */
    static Class<? extends Item> classOf(String prototype) {
        return get(prototype).getClass();
    }

    private static Map<String, Item> load() {
        Map<String, Item> byName = new LinkedHashMap<>();
        for (Item item : Items.blanks()) {
            item.validate();
            if (byName.putIfAbsent(item.prototype(), item) != null) {
                throw new IllegalStateException("two item classes are " + item.prototype());
            }
        }
        return Collections.unmodifiableMap(byName);
    }
}
