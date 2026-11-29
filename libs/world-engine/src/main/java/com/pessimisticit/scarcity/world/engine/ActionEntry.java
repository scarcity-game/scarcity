package com.pessimisticit.scarcity.world.engine;

import tools.jackson.databind.node.ObjectNode;
import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import java.util.List;
import java.util.function.Function;

/**
 * An entry about one entity's action (docs/log.md): the action as the entry carries it (without its {@code draw},
 * which is in {@code draws}), its result if it has one, and the entity's state after it, if it changed.
 */
public abstract class ActionEntry extends LogEntry {

    private final String entity;
    private final ActionInProgress actionInProgress;
    private final ObjectNode result;
    private final List<LogChange> changes;

    ActionEntry(LogTag logTag, Head head, String entity, ActionInProgress actionInProgress, ObjectNode result,
            List<LogChange> changes) {
        super(head, logTag);
        this.entity = entity;
        this.actionInProgress = actionInProgress;
        this.result = copy(result);
        this.changes = List.copyOf(changes);
    }

    /** The one change an action entry has: {@code entity} is now {@code state}. */
    static List<LogChange> changed(String entity, Entity state) {
        return List.of(LogChange.changed(entity, state));
    }

    @Override
    public String resource() {
        return entity;
    }

    public ActionInProgress actionInProgress() {
        return actionInProgress;
    }

    /** The action's result, or null when it has none. */
    public ObjectNode result() {
        return copy(result);
    }

    @Override
    public List<LogChange> changes() {
        return changes;
    }

    @Override
    final ActionEntry withVersions(Function<String, Long> version) {
        return changes.isEmpty() ? this : withChanges(resolve(changes, version));
    }

    /** This entry, the same but for {@code changes}. */
    abstract ActionEntry withChanges(List<LogChange> changes);

    @Override
    void writeBody(ObjectNode node) {
        putRecord(node, "actionInProgress", actionInProgress);
        putJson(node, "result", result);
    }
}
