package com.pessimisticit.scarcity.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.WorldJson;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class FramesTest {

    private static JsonNode json(String text) {
        return WorldJson.MODEL.fromJson(text, JsonNode.class);
    }

    @Test
    void theFramesAControllerSends() {
        assertThat(Frames.auth("t")).isEqualTo("{\"type\":\"auth\",\"token\":\"t\"}");
        assertThat(Frames.subscribe("area:a")).isEqualTo("{\"type\":\"subscribe\",\"area\":\"area:a\"}");
        assertThat(Frames.subscribeTurns()).isEqualTo("{\"type\":\"subscribe\",\"turns\":true}");
    }

    @Test
    void aTurnIsReadOnlyForTheArea() {
        String turn = "{\"type\":\"turn\",\"area\":\"area:a\",\"entity\":\"entity:e\",\"version\":7,\"since\":2.5}";
        assertThat(Frames.turn(json(turn), "area:a")).contains(new TurnFrame("area:a", "entity:e", 7, 2.5));
        assertThat(Frames.turn(json(turn), "area:b")).isEmpty();
        assertThat(Frames.turn(json("{\"type\":\"checksum\",\"area\":\"area:a\"}"), "area:a")).isEmpty();
        assertThat(Frames.turn(json("{\"type\":\"reload\",\"area\":\"area:a\"}"), "area:a")).isEmpty();
    }

    @Test
    void theFeedReadsTurnsOfEveryAreaAndOnlyItsOwnSubscribed() {
        String turn = "{\"type\":\"turn\",\"area\":\"area:b\",\"entity\":\"entity:e\",\"version\":7,\"since\":2.5}";
        assertThat(Frames.turn(json(turn), null)).contains(new TurnFrame("area:b", "entity:e", 7, 2.5));
        assertThat(Frames.subscribedTo(json("{\"type\":\"subscribed\",\"turns\":true}"), null)).isTrue();
        assertThat(Frames.subscribedTo(json("{\"type\":\"subscribed\",\"area\":\"area:b\"}"), null)).isFalse();
        assertThat(Frames.subscribedTo(json("{\"type\":\"subscribed\",\"area\":\"area:b\"}"), "area:b")).isTrue();
    }
}
