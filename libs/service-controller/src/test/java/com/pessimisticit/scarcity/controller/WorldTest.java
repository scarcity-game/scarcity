package com.pessimisticit.scarcity.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.WorldJson;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class WorldTest {

    private final StubWorld stubWorld;
    private final List<String> inArea;

    WorldTest() throws IOException {
        this.stubWorld = new StubWorld();
        this.inArea = new ArrayList<>();
    }

    @AfterEach
    void stop() {
        stubWorld.close();
    }

    private void entity(String id, double x, double y) {
        Entity e = Prototypes.get("mouse").withPosition(new Position(x, y))
                .withActions(List.of("step", "wait"))
                .withController(new com.pessimisticit.scarcity.world.model.Controller.Service("tester"));
        String json = WorldJson.toJson(e).replace("{\"resourceKind\":\"entity\",", "{");
        stubWorld.entity(id, 1, json);
        inArea.add(id);
    }

    @Test
    void entitiesReadsAllPagesUntilTotal() throws IOException {
        for (int i = 0; i < 209; i++) {
            entity("entity:" + String.format("%08x-0000-4000-8000-0000000000%02x", i, i), 1.0, 1.0);
        }
        stubWorld.children(StubWorld.AREA, inArea);

        ControllerProperties props = Fixtures.props(stubWorld.url(), "ws://unused", Fixtures.KEY);
        World world = new World(RestClient.builder(), props, new ServiceToken(RestClient.builder(), props, new TestClock()));

        List<Entity> entities = world.entities(StubWorld.AREA);

        assertThat(entities).hasSize(209);
        assertThat(stubWorld.worldRequests()).hasSize(2);

        String first = stubWorld.worldRequests().get(0).path();
        String second = stubWorld.worldRequests().get(1).path();
        assertThat(first).contains("/api/world/resources/" + StubWorld.AREA + "/children");
        String query1 = stubWorld.worldRequests().get(0).queryString();
        assertThat(query1).contains("type=entity").contains("size=200").contains("page=0");
        assertThat(second).contains("/api/world/resources/" + StubWorld.AREA + "/children");
        String query2 = stubWorld.worldRequests().get(1).queryString();
        assertThat(query2).contains("type=entity").contains("size=200").contains("page=1");
    }
}
