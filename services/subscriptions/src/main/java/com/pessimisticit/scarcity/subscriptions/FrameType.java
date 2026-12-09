package com.pessimisticit.scarcity.subscriptions;

import com.fasterxml.jackson.annotation.JsonProperty;

/** A subscription frame's {@code type}. */
public enum FrameType {
    @JsonProperty("ping") PING("ping"),
    @JsonProperty("subscribe") SUBSCRIBE("subscribe"),
    @JsonProperty("unsubscribe") UNSUBSCRIBE("unsubscribe");

    private final String name;

    FrameType(String name) {
        this.name = name;
    }

    /** The type whose name is {@code name}; throws IllegalArgumentException if none. */
    public static FrameType of(String name) {
        for (FrameType type : values()) {
            if (type.name.equals(name)) {
                return type;
            }
        }
        throw new IllegalArgumentException("unknown frame type: " + name);
    }

    /** The frame type name. */
    public String nameValue() {
        return name;
    }
}
