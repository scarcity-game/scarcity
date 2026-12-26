package com.pessimisticit.scarcity.controller;

import java.util.Optional;
import tools.jackson.databind.JsonNode;

/** A frame of docs/websocket.md that subscriptions sends a controller. */
record ServerFrame(JsonNode json) {

    /** The {@code type} of a frame from subscriptions, of those a controller acts on. */
    enum Type {
        READY("ready"),
        SUBSCRIBED("subscribed"),
        TURN("turn"),
        ERROR("error"),
        /** Any other: checksum, changes, reload, pong. */
        OTHER(null);

        private final String wireName;

        Type(String wireName) {
            this.wireName = wireName;
        }
    }

    Type type() {
        String type = json.path("type").asText();
        for (Type known : Type.values()) {
            if (type.equals(known.wireName)) {
                return known;
            }
        }
        return Type.OTHER;
    }

    /**
     * The frame as a turn in {@code area}, or in any area when {@code area} is null (the feed);
     * empty if it is another type or another area's.
     */
    Optional<TurnFrame> turn(String area) {
        String in = json.path("area").asText();
        if (type() != Type.TURN || area != null && !area.equals(in)) {
            return Optional.empty();
        }
        return Optional.of(new TurnFrame(in, json.path("entity").asText(), json.path("version").asLong(),
                json.path("since").asDouble()));
    }

    /** A {@code subscribed} frame for what was asked: the area, or the feed ({@code "turns": true}). */
    boolean subscribedTo(String area) {
        return area == null ? json.path("turns").asBoolean(false) : area.equals(json.path("area").asText());
    }
}
