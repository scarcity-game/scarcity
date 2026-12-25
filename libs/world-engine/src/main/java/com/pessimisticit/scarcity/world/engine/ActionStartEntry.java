package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.Entity;
import java.util.List;
import tools.jackson.databind.node.ObjectNode;

/** An action started (docs/log.md, "action-start"). */
public final class ActionStartEntry extends ActionEntry {

    ActionStartEntry(Heading heading, String entity, ActionInProgress actionInProgress, ObjectNode result,
            Entity state) {
        this(heading, entity, actionInProgress, result, changed(entity, state));
    }

    private ActionStartEntry(Heading heading, String entity, ActionInProgress actionInProgress,
            ObjectNode result, List<LogChange> changes) {
        super(heading, entity, actionInProgress, result, changes);
    }

    @Override
    public Kind kind() {
        return Kind.ACTION_START;
    }

    @Override
    ActionStartEntry withChanges(List<LogChange> changes) {
        return new ActionStartEntry(heading(), resource(), actionInProgress(), result(), changes);
    }
}
