package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Faction;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Placeholder;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.WallCells;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * An area, its entities, their items and its cells as the caller loaded them, with their versions.
 *
 * @param items each holder's items (a stash's, docs/items.md "Items and stashes"), by the
 *     holder's id, in the order they were added; every holder is among the entities
 * @param roots the log {@code root} of each {@code action.seq} in the
 *     entities, so an action's end joins its start's tree. A seq that is
 *     missing (its entry was pruned) is its own root.
 * @param cells the area's cells by id (docs/areas.md, "Cells"); every wall that names a cell
 *     is resolved against it here, so the engine sees each wall's shape
 * @param factions the faction relations of the area's game ({@code Game.relations()}), which the rules read
 *     ({@code experience}); {@code Factions.standard()} when it is built without them
 */
public record AreaSnapshot(Area area, List<Entity> entities, SortedMap<String, List<Item>> items,
        Map<Long, Long> roots, SortedMap<String, Cell> cells, Map<String, Faction> factions) {

    public AreaSnapshot {
        Objects.requireNonNull(area, "area");
        cells = Collections.unmodifiableSortedMap(new TreeMap<>(cells));
        WallCells wallCells = new WallCells(cells);
        entities = entities.stream().map(wallCells::resolve).toList();
        SortedMap<String, List<Item>> held = new TreeMap<>();
        items.forEach((holder, itemList) -> held.put(holder, List.copyOf(itemList)));
        items = Collections.unmodifiableSortedMap(held);
        roots = Map.copyOf(roots);
        factions = Collections.unmodifiableMap(new LinkedHashMap<>(factions));
        Set<String> ids = new HashSet<>();
        for (Entity entity : entities) {
            if (!ids.add(entity.id())) {
                throw new IllegalArgumentException("entities: " + entity.id() + " is listed twice");
            }
            checkPending(entity, area.time());
        }
        for (Map.Entry<String, List<Item>> h : items.entrySet()) {
            if (!ids.contains(h.getKey())) {
                throw new IllegalArgumentException("items: " + h.getKey() + " holds items but isn't among the entities");
            }
            for (Item item : h.getValue()) {
                if (!ids.add(item.id())) {
                    throw new IllegalArgumentException("items: " + item.id() + " is listed twice");
                }
            }
        }
    }

    /** With the standard faction relations. */
    public AreaSnapshot(Area area, List<Entity> entities, SortedMap<String, List<Item>> items,
            Map<Long, Long> roots, SortedMap<String, Cell> cells) {
        this(area, entities, items, roots, cells, Factions.standard());
    }

    /** Without cells. */
    public AreaSnapshot(Area area, List<Entity> entities, SortedMap<String, List<Item>> items, Map<Long, Long> roots) {
        this(area, entities, items, roots, new TreeMap<>());
    }

    /** Without items or cells. */
    public AreaSnapshot(Area area, List<Entity> entities, Map<Long, Long> roots) {
        this(area, entities, new TreeMap<>(), roots);
    }

    public static AreaSnapshot of(Area area, List<Entity> entities) {
        return new AreaSnapshot(area, entities, Map.of());
    }

    /** Whether a user's character is in it, or on its way here. */
    public boolean holdsCharacter() {
        return entities.stream().map(entity -> entity instanceof Placeholder place ? place.entity() : entity)
                .anyMatch(entity -> entity instanceof Player player && player.usersCharacter());
    }

    /** The area as the rules read it, its items included: for working something out without an advance. */
    public AreaView view() {
        return new AreaRun(this);
    }

    /** An action that ends before the area's time would make time run backwards. */
    private static void checkPending(Entity entity, double time) {
        ActionInProgress actionInProgress = entity.actionInProgress();
        if (actionInProgress != null && actionInProgress.end() < time) {
            throw new IllegalArgumentException("entities: " + entity.id() + ": action ends at " + actionInProgress.end()
                    + ", before the area's time " + time);
        }
    }
}
