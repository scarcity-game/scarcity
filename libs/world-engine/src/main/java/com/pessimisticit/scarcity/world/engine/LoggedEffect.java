package com.pessimisticit.scarcity.world.engine;

import java.util.Objects;
import tools.jackson.databind.node.ObjectNode;

/** An effect entry's {@code effect}: {@code {"type", "params"}}. */
public record LoggedEffect(String type, ObjectNode params) {

    public LoggedEffect {
        Objects.requireNonNull(type, "type");
        params = Objects.requireNonNull(params, "params").deepCopy();
    }

    @Override
    public ObjectNode params() {
        return params.deepCopy();
    }
}
