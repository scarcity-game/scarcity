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
        assertThat(new AuthFrame("t").json()).isEqualTo("{\"type\":\"auth\",\"token\":\"t\"}");
        assertThat(SubscribeFrame.toArea("area:a").json()).isEqualTo("{\"type\":\"subscribe\",\"area\":\"area:a\"}");
        assertThat(SubscribeFrame.toTurnFeed().json()).isEqualTo("{\"type\":\"subscribe\",\"turns\":true}");
    }

    @Test
    void aTurnIsReadOnlyForTheArea() {
        String turn = "{\"type\":\"turn\",\"area\":\"area:a\",\"entity\":\"entity:e\",\"version\":7,\"since\":2.5}";
        assertThat(new ServerFrame(json(turn)).turn("area:a")).contains(new TurnFrame("area:a", "entity:e", 7, 2.5));
        assertThat(new ServerFrame(json(turn)).turn("area:b")).isEmpty();
        assertThat(new ServerFrame(json("{\"type\":\"checksum\",\"area\":\"area:a\"}")).turn("area:a")).isEmpty();
        assertThat(new ServerFrame(json("{\"type\":\"reload\",\"area\":\"area:a\"}")).turn("area:a")).isEmpty();
    }

    @Test
    void theFeedReadsTurnsOfEveryAreaAndOnlyItsOwnSubscribed() {
        String turn = "{\"type\":\"turn\",\"area\":\"area:b\",\"entity\":\"entity:e\",\"version\":7,\"since\":2.5}";
        assertThat(new ServerFrame(json(turn)).turn(null)).contains(new TurnFrame("area:b", "entity:e", 7, 2.5));
        assertThat(new ServerFrame(json("{\"type\":\"subscribed\",\"turns\":true}")).subscribedTo(null)).isTrue();
        assertThat(new ServerFrame(json("{\"type\":\"subscribed\",\"area\":\"area:b\"}")).subscribedTo(null)).isFalse();
        assertThat(new ServerFrame(json("{\"type\":\"subscribed\",\"area\":\"area:b\"}")).subscribedTo("area:b"))
                .isTrue();
    }
}
