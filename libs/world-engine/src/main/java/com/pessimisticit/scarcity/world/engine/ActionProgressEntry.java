package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.Entity;
import java.util.List;
import tools.jackson.databind.node.ObjectNode;

/** A channel moved on to its entry's time (docs/log.md, "action-progress"). */
public final class ActionProgressEntry extends ActionEntry {

    ActionProgressEntry(Heading heading, String entity, ActionInProgress actionInProgress, ObjectNode result,
            Entity state) {
        super(heading, entity, actionInProgress, result, changed(entity, state));
    }

    private ActionProgressEntry(Heading heading, String entity, ActionInProgress actionInProgress, ObjectNode result,
            List<LogChange> changes) {
        super(heading, entity, actionInProgress, result, changes);
    }

    @Override
    public Kind kind() {
        return Kind.ACTION_PROGRESS;
    }

    @Override
    ActionProgressEntry withChanges(List<LogChange> changes) {
        return new ActionProgressEntry(heading(), resource(), actionInProgress(), result(), changes);
    }
}
