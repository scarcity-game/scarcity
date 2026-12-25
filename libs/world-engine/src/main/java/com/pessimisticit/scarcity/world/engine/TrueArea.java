package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.Resource;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** An area as it truly is, moved on entry by entry: what {@link Fog} looks at. */
final class TrueArea {

    private final Map<String, Entity> entities;
    private final Map<String, Cell> cells;
    private final Map<String, Map<String, Item>> items;
    private final Map<String, String> holders;

    TrueArea(AreaSnapshot snapshot) {
        this.entities = new TreeMap<>();
        this.cells = new TreeMap<>(snapshot.cells());
        this.items = new HashMap<>();
        this.holders = new HashMap<>();
        snapshot.entities().forEach(entity -> entities.put(entity.id(), entity));
        snapshot.items().forEach((holder, held) -> held.forEach(item -> hold(holder, item.id(), item)));
    }

    private void hold(String holder, String id, Item item) {
        holders.put(id, holder);
        items.computeIfAbsent(holder, _ -> new LinkedHashMap<>()).put(id, item);
    }

    Collection<Entity> entities() {
        return entities.values();
    }

    Collection<Cell> cells() {
        return cells.values();
    }

    Optional<Entity> entity(String id) {
        return Optional.ofNullable(entities.get(id));
    }

    /** The state of {@code id}, which {@code parent} held; empty if it isn't there now. */
    Optional<Resource> state(String id, String parent) {
        Resource state = switch (Ids.kindOf(id)) {
            case ENTITY -> entities.get(id);
            case CELL -> cells.get(id);
            case ITEM -> itemsOf(parent).get(id);
            case AREA, GAME -> null;
        };
        return Optional.ofNullable(state);
    }

    boolean has(String id) {
        return entities.containsKey(id) || cells.containsKey(id);
    }

    Map<String, Item> itemsOf(String holder) {
        return items.getOrDefault(holder, Map.of());
    }

    Optional<String> holderOf(String item) {
        return Optional.ofNullable(holders.get(item));
    }

    /** The character a user plays here, whose sight the view is; until areas have several players there is one. */
    Optional<Entity> viewer() {
        return entities.values().stream().filter(entity -> entity instanceof Player player && player.usersCharacter()).findFirst();
    }

    /** Moves on by {@code change}; whether it changed what can be seen through. */
    boolean apply(LogChange change) {
        String id = change.id();
        return switch (ResourceKind.of(change.type())) {
            case ENTITY -> applyEntity(id, (Entity) named(change));
            case CELL -> {
                cells.put(id, (Cell) named(change));
                yield true;
            }
            case ITEM -> {
                applyItem(change);
                yield false;
            }
            case AREA, GAME -> false;
        };
    }

    /** The state with its id: one the advance also destroys is never stored, and has none. */
    private static Resource named(LogChange change) {
        Resource state = change.state();
        return state == null || state.id() != null ? state : state.withId(change.id());
    }

    private boolean applyEntity(String id, Entity state) {
        Entity before;
        if (state == null) {
            before = entities.remove(id);
        } else {
            before = entities.put(id, state.cell() == null ? state : resolved(state));
        }
        return opaque(before) || opaque(state);
    }

    private Entity resolved(Entity wall) {
        Cell cell = cells.get(wall.cell());
        return cell == null ? wall : wall.resolve(cell);
    }

    private static boolean opaque(Entity entity) {
        return entity != null && !entity.overlap() && (entity.cell() != null || entity.polygon() != null);
    }

    private void applyItem(LogChange change) {
        String id = change.id();
        String holder = change.parent() == null ? holders.get(id) : change.parent();
        if (change.op() == LogChange.Op.DESTROYED) {
            holders.remove(id);
            itemsOf(holder).remove(id);
        } else {
            hold(holder, id, (Item) named(change));
        }
    }
}
