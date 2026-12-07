package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import java.util.List;
import tools.jackson.databind.node.ObjectNode;



/** A channel moved on to its entry's time (docs/log.md, "action-progress"). */
public final class ActionProgressEntry extends ActionEntry {

    ActionProgressEntry(LogTag logTag, Head head, String entity, ActionInProgress actionInProgress, ObjectNode result, Entity state) {
        super(logTag, head, entity, actionInProgress, result, changed(entity, state));
    }

    private ActionProgressEntry(LogTag logTag, Head head, String entity, ActionInProgress actionInProgress, ObjectNode result,
            List<LogChange> changes) {
        super(logTag, head, entity, actionInProgress, result, changes);
    }

    @Override
    public Kind kind() {
        return Kind.ACTION_PROGRESS;
    }

    @Override
    ActionProgressEntry withChanges(List<LogChange> changes) {
        return new ActionProgressEntry(logTag(), head(), resource(), actionInProgress(), result(), changes);
    }
}
