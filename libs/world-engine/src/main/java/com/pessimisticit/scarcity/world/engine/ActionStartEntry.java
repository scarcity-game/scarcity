package com.pessimisticit.scarcity.world.engine;

import tools.jackson.databind.node.ObjectNode;
import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import java.util.List;

/** An action started (docs/log.md, "action-start"), with the draws that chose or timed it. */
public final class ActionStartEntry extends ActionEntry {

    private final List<LoggedDraw> draws;

    ActionStartEntry(LogTag logTag, Head head, String entity, ActionInProgress actionInProgress, List<LoggedDraw> draws,
            ObjectNode result, Entity state) {
        this(logTag, head, entity, actionInProgress, draws, result, changed(entity, state));
    }

    private ActionStartEntry(LogTag logTag, Head head, String entity, ActionInProgress actionInProgress,
            List<LoggedDraw> draws, ObjectNode result, List<LogChange> changes) {
        super(logTag, head, entity, actionInProgress, result, changes);
        this.draws = List.copyOf(draws);
    }

    @Override
    public Kind kind() {
        return Kind.ACTION_START;
    }

    @Override
    public List<LoggedDraw> draws() {
        return draws;
    }

    @Override
    ActionStartEntry withChanges(List<LogChange> changes) {
        return new ActionStartEntry(logTag(), head(), resource(), actionInProgress(), draws, result(), changes);
    }
}
