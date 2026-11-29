package com.pessimisticit.scarcity.world.engine;

import tools.jackson.databind.node.ObjectNode;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.rules.MessageType;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * A {@code snapshot} (docs/log.md, "Snapshots and pruning"): the area and every entity, item and cell, with their
 * current versions. The caller writes one first when one is due, and gives the engine {@code seq + 1} as its next seq.
 * The first snapshot of an area that generation made also has its {@code generation} ({@code tessellation} and
 * {@code generator}) and every draw that made it.
 */
public final class SnapshotEntry extends LogEntry {

    private final List<LogChange> changes;
    private final List<LoggedDraw> draws;
    private final ObjectNode generation;

    public SnapshotEntry(long seq, AreaSnapshot snapshot) {
        this(seq, snapshot, null, List.of());
    }

    public SnapshotEntry(long seq, AreaSnapshot snapshot, ObjectNode generation, List<LoggedDraw> draws) {
        super(new Head(seq, snapshot.area().time(), null, seq), MessageType.SNAPSHOT.tag());
        this.changes = List.copyOf(changesOf(snapshot));
        this.draws = List.copyOf(draws);
        this.generation = copy(generation);
    }

    private static List<LogChange> changesOf(AreaSnapshot snapshot) {
        List<LogChange> changes = new ArrayList<>();
        changes.add(new LogChange(snapshot.area().id(), "area", LogChange.Op.SNAPSHOT, snapshot.area().version(),
                snapshot.area(), null));
        snapshot.entities().stream()
                .sorted(Comparator.comparing(Entity::id))
                .forEach(e -> changes.add(new LogChange(e.id(), "entity", LogChange.Op.SNAPSHOT, e.version(), e, null)));
        snapshot.items().forEach((holder, items) -> items.forEach(item -> changes.add(
                new LogChange(item.id(), "item", LogChange.Op.SNAPSHOT, item.version(), item, holder))));
        snapshot.cells().values().forEach(cell -> changes.add(
                new LogChange(cell.id(), "cell", LogChange.Op.SNAPSHOT, cell.version(), cell, null)));
        return changes;
    }

    @Override
    public Kind kind() {
        return Kind.SNAPSHOT;
    }

    @Override
    public List<LogChange> changes() {
        return changes;
    }

    @Override
    public List<LoggedDraw> draws() {
        return draws;
    }

    /** The generation that made the area, on its first snapshot; else null. */
    public ObjectNode generation() {
        return copy(generation);
    }

    @Override
    void writeBody(ObjectNode node) {
        putJson(node, "generation", generation);
    }
}
