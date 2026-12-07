package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import java.util.List;
import tools.jackson.databind.node.ObjectNode;

/** An action started (docs/log.md, "action-start"). */
public final class ActionStartEntry extends ActionEntry {

    ActionStartEntry(LogTag logTag, Head head, String entity, ActionInProgress actionInProgress, ObjectNode result,
            Entity state) {
        this(logTag, head, entity, actionInProgress, result, changed(entity, state));
    }

    private ActionStartEntry(LogTag logTag, Head head, String entity, ActionInProgress actionInProgress,
            ObjectNode result, List<LogChange> changes) {
        super(logTag, head, entity, actionInProgress, result, changes);
    }

    @Override
    public Kind kind() {
        return Kind.ACTION_START;
    }

    @Override
    ActionStartEntry withChanges(List<LogChange> changes) {
        return new ActionStartEntry(logTag(), head(), resource(), actionInProgress(), result(), changes);
    }
}
