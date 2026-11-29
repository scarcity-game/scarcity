package com.pessimisticit.scarcity.world.engine;

import tools.jackson.databind.node.ObjectNode;
import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import java.util.List;

/** An effect interrupted an action (docs/log.md, "action-interrupted"). */
public final class ActionInterruptedEntry extends ActionEntry {

    ActionInterruptedEntry(LogTag logTag, Head head, String entity, ActionInProgress actionInProgress, ObjectNode result, Entity state) {
        super(logTag, head, entity, actionInProgress, result, changed(entity, state));
    }

    private ActionInterruptedEntry(LogTag logTag, Head head, String entity, ActionInProgress actionInProgress, ObjectNode result,
            List<LogChange> changes) {
        super(logTag, head, entity, actionInProgress, result, changes);
    }

    @Override
    public Kind kind() {
        return Kind.ACTION_INTERRUPTED;
    }

    @Override
    ActionInterruptedEntry withChanges(List<LogChange> changes) {
        return new ActionInterruptedEntry(logTag(), head(), resource(), actionInProgress(), result(), changes);
    }
}
