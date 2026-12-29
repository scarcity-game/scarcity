package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Resource;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.SortedMap;
import java.util.TreeMap;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/**
 * A player's view of an area (docs/resources.md, "What a player sees").
 *
 * @param area the area as the player is told of it, at the view's version
 * @param things its entities, items and cells by id, in the order they were first seen
 */
public record SeenArea(Area area, Map<String, Seen> things) {

    public SeenArea {
        Objects.requireNonNull(area, "area");
        things = Collections.unmodifiableMap(new LinkedHashMap<>(things));
    }

    /**
     * The area with the entities, items and cells of this view. A wall whose cell isn't in it has no shape, and is left
     * out.
     */
    public AreaView areaView() {
        Map<String, Cell> cells = new HashMap<>();
        Map<String, Entity> entities = new HashMap<>();
        SortedMap<String, Item> items = new TreeMap<>();
        Map<String, List<String>> held = new HashMap<>();
        things.forEach((id, seen) -> {
            if (seen.resource() instanceof Cell cell) {
                cells.put(id, cell);
            } else if (seen.resource() instanceof Entity entity) {
                entities.put(id, entity);
            } else if (seen.resource() instanceof Item item) {
                items.put(id, item);
                held.computeIfAbsent(seen.parent(), _ -> new ArrayList<>()).add(id);
            }
        });
        entities.values().removeIf(entity -> entity.cell() != null && !cells.containsKey(entity.cell()));
        return new WithItems(AreaView.of(area.id(), area, entities, cells), items, held);
    }

    /** {@code known} with the items its entities hold. */
    private record WithItems(AreaView known, SortedMap<String, Item> items, Map<String, List<String>> held)
            implements AreaView {

        @Override
        public String areaId() {
            return known.areaId();
        }

        @Override
        public Area area() {
            return known.area();
        }

        @Override
        public SortedMap<String, Entity> entities() {
            return known.entities();
        }

        @Override
        public SortedMap<String, Cell> cells() {
            return known.cells();
        }

        @Override
        public List<String> itemsIn(String parentId) {
            return held.getOrDefault(parentId, List.of());
        }
    }

    /** {@code entry}, a snapshot of the area, as the player reads it: it holds only what is in this view. */
    public SeenEntry snapshot(SnapshotEntry entry) {
        ObjectNode body = entry.bodyJson();
        body.set("changes", snapshotChanges());
        return new SeenEntry(entry.seq(), body);
    }

    /** The {@code changes} of a snapshot of this view: the area, then everything seen. */
    public ArrayNode snapshotChanges() {
        ArrayNode changes = JsonNodeFactory.instance.arrayNode();
        changes.add(snapshotted(area, null).toJson());
        things.values().forEach(seen -> changes.add(snapshotted(seen.resource(),
                seen.resource().resourceKind() == ResourceKind.ITEM ? seen.parent() : null).toJson()));
        return changes;
    }

    private static LogChange snapshotted(Resource resource, String parent) {
        return new LogChange(resource.id(), resource.resourceKind().prefix(), LogChange.Op.SNAPSHOT, resource.version(),
                resource, parent);
    }
}
