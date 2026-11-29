package com.pessimisticit.scarcity.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import static com.pessimisticit.scarcity.controller.StubWorld.Request;

class WorldTest {

    private final StubWorld stubWorld;

    WorldTest() throws IOException {
        this.stubWorld = new StubWorld();
    }

    @AfterEach
    void stop() {
        stubWorld.close();
    }

    private World world() {
        ControllerProperties props = Fixtures.props(stubWorld.url(), "ws://unused", Fixtures.KEY);
        return new World(RestClient.builder(), props, stubWorld.serviceToken());
    }

    @Test
    void entitiesReturnsAllPagesWhenThereAreMoreThanPageSize() {
        String area = StubWorld.AREA;
        List<String> entityIds = new ArrayList<>();

        for (int i = 0; i < 209; i++) {
            String id = "entity:" + String.format("%08x-0000-4000-8000-00000000%04d", i, i);
            entityIds.add(id);
            stubWorld.entity(id, 1, entityJson(id, 1.0, 1.0));
        }
        stubWorld.children(area, entityIds);

        World world = world();
        List<Entity> entities = world.entities(area);

        assertThat(entities).hasSize(209);
        assertThat(stubWorld.worldRequests()).hasSize(2);

        List<String> paths = stubWorld.worldRequests().stream()
                .map(Request::full_path)
                .toList();
        assertThat(paths).containsExactly(
                "/api/world/resources/area:00000000-0000-4000-8000-000000000002/children?type=entity&size=200&page=0",
                "/api/world/resources/area:00000000-0000-4000-8000-000000000002/children?type=entity&size=200&page=1"
        );
    }

    @Test
    void entitiesWithExactlyOnePage() {
        String area = StubWorld.AREA;
        List<String> entityIds = new ArrayList<>();

        for (int i = 0; i < 150; i++) {
            String id = "entity:" + String.format("%08x-0000-4000-8000-00000000%04d", i, i);
            entityIds.add(id);
            stubWorld.entity(id, 1, entityJson(id, 1.0, 1.0));
        }
        stubWorld.children(area, entityIds);

        World world = world();
        List<Entity> entities = world.entities(area);

        assertThat(entities).hasSize(150);
        assertThat(stubWorld.worldRequests()).hasSize(1);
    }

    @Test
    void entitiesWithExactlyPageSize() {
        String area = StubWorld.AREA;
        List<String> entityIds = new ArrayList<>();

        for (int i = 0; i < World.PAGE; i++) {
            String id = "entity:" + String.format("%08x-0000-4000-8000-00000000%04d", i, i);
            entityIds.add(id);
            stubWorld.entity(id, 1, entityJson(id, 1.0, 1.0));
        }
        stubWorld.children(area, entityIds);

        World world = world();
        List<Entity> entities = world.entities(area);

        assertThat(entities).hasSize(World.PAGE);
        assertThat(stubWorld.worldRequests()).hasSize(1);
    }

    @Test
    void entitiesWithThreePages() {
        String area = StubWorld.AREA;
        List<String> entityIds = new ArrayList<>();

        for (int i = 0; i < 450; i++) {
            String id = "entity:" + String.format("%08x-0000-4000-8000-00000000%04d", i, i);
            entityIds.add(id);
            stubWorld.entity(id, 1, entityJson(id, 1.0, 1.0));
        }
        stubWorld.children(area, entityIds);

        World world = world();
        List<Entity> entities = world.entities(area);

        assertThat(entities).hasSize(450);
        assertThat(stubWorld.worldRequests()).hasSize(3);
    }

    private String entityJson(String id, double x, double y) {
        Entity mouse = Prototypes.get("mouse").withPosition(new Position(x, y)).withActions(List.of("step", "wait"))
                .withController(new com.pessimisticit.scarcity.world.model.Controller.Service("tester"));
        return WorldJson.toJson(mouse).replace("{\"resourceKind\":\"entity\",", "{");
    }
}
