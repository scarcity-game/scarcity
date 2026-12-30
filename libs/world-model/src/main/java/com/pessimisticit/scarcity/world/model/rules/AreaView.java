package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.WallCells;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;

/** A read-only view of an area and its entities, as they are now. */
public interface AreaView {

    String areaId();

    Area area();

    /**
     * The game time now, which rules read numbers as of ({@link Entity#changed}): within an advance that of the event
     * being run, which {@code area().time()} is not.
     */
    default double time() {
        return area().time();
    }

    /** The entities of the area, ascending by id (created ones included, destroyed ones not). */
    SortedMap<String, Entity> entities();

    /** The area's items (in its stashes and carried by its creatures), by id; none unless the view holds them. */
    default SortedMap<String, Item> items() {
        return Collections.emptySortedMap();
    }

    /** The ids of the items {@code parentId} holds, in the order they were added; none unless the view holds items. */
    default List<String> itemsIn(String parentId) {
        return List.of();
    }

    /** The entity that holds the item {@code id} (a stash, or a creature that carries it); empty if no entity does. */
    default Optional<String> holderOf(String id) {
        return entities().keySet().stream().filter(entityId -> itemsIn(entityId).contains(id)).findFirst();
    }

    default Item peekItem(String id) {
        Item state = items().get(id);
        if (state == null) {
            throw new IllegalArgumentException("no item " + id + " in " + areaId());
        }
        return state;
    }

    /** The area's cells, by id (docs/areas.md, "Cells"); none unless the view holds them. */
    default SortedMap<String, Cell> cells() {
        return Collections.emptySortedMap();
    }

    /**
     * The faction relations of the area's game (docs/creatures.md, "Factions"), which a rule that needs to know who is
     * hostile to whom reads; {@link Factions#standard()} unless the view says otherwise.
     */
    default Factions factions() {
        return Factions.standard();
    }

    default boolean exists(String id) {
        return entities().containsKey(id);
    }

    /** Whether {@code id} is an entity in the area that a user plays: its controller is a user. */
    default boolean playedByUser(String id) {
        return exists(id) && peek(id).controller() instanceof Controller.User;
    }

    /**
     * The entity's state.
     *
     * @throws IllegalArgumentException if there is no such entity
     */
    default Entity peek(String id) {
        Entity state = entities().get(id);
        if (state == null) {
            throw new IllegalArgumentException("no entity " + id + " in " + areaId());
        }
        return state;
    }

    /** The same, but {@code holder}, one of its entities, is as given here and holds {@code held}, in that order. */
    default AreaView holding(Entity holder, List<Item> held) {
        return new Holding(this, holder, held);
    }

    static AreaView of(String areaId, Area area, Map<String, Entity> entities) {
        return new Snapshot(areaId, area, entities);
    }

    /**
     * A fixed view with the area's cells, each wall resolved against the cell it names
     * ({@link WallCells#resolve}).
     *
     * @throws IllegalArgumentException if a wall names a cell that isn't among {@code cells}
     */
    static AreaView of(String areaId, Area area, Map<String, Entity> entities, Map<String, Cell> cells) {
        Map<String, Entity> resolved = new TreeMap<>();
        WallCells wallCells = new WallCells(cells);
        entities.forEach((id, entity) -> resolved.put(id, wallCells.resolve(entity)));
        return new WithCells(areaId, area, Collections.unmodifiableSortedMap(new TreeMap<>(resolved)),
                Collections.unmodifiableSortedMap(new TreeMap<>(cells)));
    }

    /** A fixed view that holds the area's cells. */
    record WithCells(String areaId, Area area, SortedMap<String, Entity> entities, SortedMap<String, Cell> cells)
            implements AreaView {
    }

    /** A fixed view, for validating a start and for tests. */
    record Snapshot(String areaId, Area area, SortedMap<String, Entity> entities) implements AreaView {

        Snapshot(String areaId, Area area, Map<String, Entity> entities) {
            this(areaId, area, Collections.unmodifiableSortedMap(new TreeMap<>(entities)));
        }
    }
}
