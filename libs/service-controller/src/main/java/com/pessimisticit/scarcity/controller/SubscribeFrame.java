package com.pessimisticit.scarcity.controller;

import com.pessimisticit.scarcity.world.model.WorldJson;

/**
 * The {@code subscribe} frame of docs/websocket.md, for one area or for the turn feed. Its components are
 * the wire keys, in order; the null one isn't sent.
 */
record SubscribeFrame(String type, String area, Boolean turns) {

    private static final String TYPE = "subscribe";

    static SubscribeFrame toArea(String area) {
        return new SubscribeFrame(TYPE, area, null);
    }

    /** The turn feed (docs/websocket.md): every area this socket's principal is up in. */
    static SubscribeFrame toTurnFeed() {
        return new SubscribeFrame(TYPE, null, true);
    }

    String json() {
        return WorldJson.MODEL.toJson(this);
    }
}
