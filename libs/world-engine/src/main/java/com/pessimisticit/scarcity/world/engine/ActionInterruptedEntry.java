package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.Entity;
import java.util.List;
import tools.jackson.databind.node.ObjectNode;

/** An effect interrupted an action (docs/log.md, "action-interrupted"). */
public final class ActionInterruptedEntry extends ActionEntry {

    ActionInterruptedEntry(Heading heading, String entity, ActionInProgress actionInProgress, ObjectNode result,
            Entity state) {
        super(heading, entity, actionInProgress, result, changed(entity, state));
    }

    private ActionInterruptedEntry(Heading heading, String entity, ActionInProgress actionInProgress, ObjectNode result,
            List<LogChange> changes) {
        super(heading, entity, actionInProgress, result, changes);
    }

    @Override
    public Kind kind() {
        return Kind.ACTION_INTERRUPTED;
    }

    @Override
    ActionInterruptedEntry withChanges(List<LogChange> changes) {
        return new ActionInterruptedEntry(heading(), resource(), actionInProgress(), result(), changes);
    }
}
