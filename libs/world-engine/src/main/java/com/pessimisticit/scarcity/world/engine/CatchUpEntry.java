package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.rules.MessageType;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/** The area's time moved from {@code from} to {@code to} with nothing happening (docs/log.md, "catch-up"). */
public final class CatchUpEntry extends SettledEntry {

    private final double from;
    private final double to;

    CatchUpEntry(Head head, double from, double to) {
        super(head, MessageType.TURN.tag());
        this.from = from;
        this.to = to;
    }

    @Override
    public Kind kind() {
        return Kind.CATCH_UP;
    }

    /** {@code {from, to}}. */
    public ObjectNode result() {
        ObjectNode result = JsonNodeFactory.instance.objectNode();
        result.put("from", from);
        result.put("to", to);
        return result;
    }

    @Override
    void writeBody(ObjectNode node) {
        node.set("result", result());
    }
}
