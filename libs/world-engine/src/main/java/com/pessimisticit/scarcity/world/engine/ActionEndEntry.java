package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.Entity;
import java.util.List;
import tools.jackson.databind.node.ObjectNode;

/** An action ended (docs/log.md, "action-end"). */
public final class ActionEndEntry extends ActionEntry {

    ActionEndEntry(Heading heading, String entity, ActionInProgress actionInProgress, ObjectNode result, Entity state) {
        super(heading, entity, actionInProgress, result, changed(entity, state));
    }

    private ActionEndEntry(Heading heading, String entity, ActionInProgress actionInProgress, ObjectNode result,
            List<LogChange> changes) {
        super(heading, entity, actionInProgress, result, changes);
    }

    @Override
    public Kind kind() {
        return Kind.ACTION_END;
    }

    @Override
    ActionEndEntry withChanges(List<LogChange> changes) {
        return new ActionEndEntry(heading(), resource(), actionInProgress(), result(), changes);
    }
}
