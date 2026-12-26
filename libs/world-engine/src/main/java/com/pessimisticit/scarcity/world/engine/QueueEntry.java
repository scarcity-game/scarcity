package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.rules.MessageType;
import tools.jackson.databind.node.ObjectNode;

/** The queue written without an intent (docs/log.md, "queue"); it changes no entity. */
public final class QueueEntry extends SettledEntry {

    QueueEntry(Head head) {
        super(head, MessageType.TURN.tag());
    }

    @Override
    public Kind kind() {
        return Kind.QUEUE;
    }

    @Override
    void writeBody(ObjectNode node) {
        // a queue has no keys of its own
    }
}
