package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.rules.MessageType;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** An {@code intent} (docs/log.md): who sent which action for which entity, and what it reported. */
public final class IntentEntry extends SettledEntry {

    private final String entity;
    private final Controller controller;
    private final ActionSpec actionSpec;
    private final JsonNode reported;

    IntentEntry(Head head, String entity, Controller controller, ActionSpec actionSpec, JsonNode reported) {
        super(head, MessageType.INTENT.tag());
        this.entity = entity;
        this.controller = controller;
        this.actionSpec = actionSpec;
        this.reported = reported == null ? null : reported.deepCopy();
    }

    @Override
    public Kind kind() {
        return Kind.INTENT;
    }

    @Override
    public String resource() {
        return entity;
    }

    public Controller controller() {
        return controller;
    }

    public ActionSpec actionSpec() {
        return actionSpec;
    }

    /** What the controller reported with the intent, or null. */
    public JsonNode reported() {
        return reported == null ? null : reported.deepCopy();
    }

    @Override
    void writeBody(ObjectNode node) {
        putRecord(node, "controller", controller);
        putRecord(node, "actionSpec", actionSpec);
        if (reported != null) {
            node.set("reported", reported.deepCopy());
        }
    }
}
