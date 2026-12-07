package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import java.util.List;
import tools.jackson.databind.node.ObjectNode;

/** An action ended (docs/log.md, "action-end"). */
public final class ActionEndEntry extends ActionEntry {

    ActionEndEntry(LogTag logTag, Head head, String entity, ActionInProgress actionInProgress, ObjectNode result, Entity state) {
        super(logTag, head, entity, actionInProgress, result, changed(entity, state));
    }

    private ActionEndEntry(LogTag logTag, Head head, String entity, ActionInProgress actionInProgress, ObjectNode result,
            List<LogChange> changes) {
        super(logTag, head, entity, actionInProgress, result, changes);
    }

    @Override
    public Kind kind() {
        return Kind.ACTION_END;
    }

    @Override
    ActionEndEntry withChanges(List<LogChange> changes) {
        return new ActionEndEntry(logTag(), head(), resource(), actionInProgress(), result(), changes);
    }
}
