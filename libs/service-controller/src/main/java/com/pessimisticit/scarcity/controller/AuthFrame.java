package com.pessimisticit.scarcity.controller;

import com.pessimisticit.scarcity.world.model.WorldJson;

/** The {@code auth} frame of docs/websocket.md: the service token. Its components are the wire keys, in order. */
record AuthFrame(String type, String token) {

    AuthFrame(String token) {
        this("auth", token);
    }

    String json() {
        return WorldJson.MODEL.toJson(this);
    }

    /** Never the token: it is never logged. */
    @Override
    public String toString() {
        return "AuthFrame[type=" + type + ", token=***]";
    }
}
