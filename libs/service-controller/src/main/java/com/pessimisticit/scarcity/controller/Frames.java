package com.pessimisticit.scarcity.controller;

import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import tools.jackson.databind.JsonNode;

/** The frames of docs/websocket.md that a controller sends and reads. */
final class Frames {

    private Frames() {
    }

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

        static Type of(JsonNode frame) {
            String type = frame.path("type").asText();
            for (Type known : values()) {
                if (type.equals(known.wireName)) {
                    return known;
                }
            }
            return OTHER;
        }
    }

    static String auth(String token) {
        return frame("auth", "token", token);
    }

    static String subscribe(String area) {
        return frame("subscribe", "area", area);
    }

    /** The turn feed (docs/websocket.md): every area this socket's principal is up in. */
    static String subscribeTurns() {
        Map<String, Object> frame = new LinkedHashMap<>();
        frame.put("type", "subscribe");
        frame.put("turns", true);
        return WorldJson.MODEL.toJson(frame);
    }

    /**
     * {@code frame} as a turn in {@code area}, or in any area when {@code area} is null (the feed);
     * empty if it is another type or another area's.
     */
    static Optional<TurnFrame> turn(JsonNode frame, String area) {
        String in = frame.path("area").asText();
        if (!"turn".equals(frame.path("type").asText()) || area != null && !area.equals(in)) {
            return Optional.empty();
        }
        return Optional.of(new TurnFrame(in, frame.path("entity").asText(), frame.path("version").asLong(),
                frame.path("since").asDouble()));
    }

    /** A {@code subscribed} frame for what was asked: the area, or the feed ({@code "turns": true}). */
    static boolean subscribedTo(JsonNode frame, String area) {
        return area == null ? frame.path("turns").asBoolean(false) : area.equals(frame.path("area").asText());
    }

    /** {@code {"type": type, key: value}}, in that order. */
    private static String frame(String type, String key, String value) {
        Map<String, String> frame = new LinkedHashMap<>();
        frame.put("type", type);
        frame.put(key, value);
        return WorldJson.MODEL.toJson(frame);
    }
}
