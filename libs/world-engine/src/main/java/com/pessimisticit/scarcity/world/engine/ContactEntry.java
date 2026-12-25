package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.rules.MessageType;
import java.util.Set;
import tools.jackson.databind.node.ObjectNode;

/** A moving entity touched something (docs/log.md, "contact"). */
public final class ContactEntry extends SettledEntry {

    private final String entity;
    private final ObjectNode result;

    ContactEntry(Head head, String entity, ObjectNode result) {
        super(head, MessageType.MOVEMENT.tag());
        this.entity = entity;
        this.result = copy(result);
    }

    @Override
    public Kind kind() {
        return Kind.CONTACT;
    }

    @Override
    public String resource() {
        return entity;
    }

    @Override
    Set<String> about() {
        return texts(result.path("resources"));
    }

    public ObjectNode result() {
        return copy(result);
    }

    @Override
    void writeBody(ObjectNode node) {
        putJson(node, "result", result);
    }
}
