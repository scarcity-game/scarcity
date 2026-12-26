package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.ActionInProgress;
import java.util.List;

/** An action was cancelled (docs/log.md, "action-cancelled"): it has no result and changes nothing. */
public final class ActionCancelledEntry extends ActionEntry {

    ActionCancelledEntry(Heading heading, String entity, ActionInProgress actionInProgress) {
        super(heading, entity, actionInProgress, null, List.of());
    }

    @Override
    public Kind kind() {
        return Kind.ACTION_CANCELLED;
    }

    @Override
    ActionCancelledEntry withChanges(List<LogChange> changes) {
        return this;
    }
}
