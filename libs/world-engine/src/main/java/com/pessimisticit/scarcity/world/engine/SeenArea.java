package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Resource;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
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
     * The area with the entities and cells of this view. A wall whose cell isn't in it has no shape, and is left out.
     */
    public AreaView areaView() {
        Map<String, Cell> cells = new HashMap<>();
        Map<String, Entity> entities = new HashMap<>();
        things.forEach((id, seen) -> {
            if (seen.resource() instanceof Cell cell) {
                cells.put(id, cell);
            } else if (seen.resource() instanceof Entity entity) {
                entities.put(id, entity);
            }
        });
        entities.values().removeIf(entity -> entity.cell() != null && !cells.containsKey(entity.cell()));
        return AreaView.of(area.id(), area, entities, cells);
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
