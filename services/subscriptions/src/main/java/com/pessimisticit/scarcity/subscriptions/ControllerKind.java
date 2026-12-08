package com.pessimisticit.scarcity.subscriptions;

import java.util.Map;

/**
 * The kind of controller in an entity's {@code controller} node.
 */
enum ControllerKind {
    USER,
    SERVICE;

    private static final Map<String, ControllerKind> MAP = Map.of(
            "user", USER,
            "service", SERVICE
    );

    static ControllerKind fromString(String kind) {
        ControllerKind k = MAP.get(kind);
        if (k == null) {
            throw new IllegalArgumentException("Unknown controller kind: " + kind);
        }
        return k;
    }
}
