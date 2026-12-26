package com.pessimisticit.scarcity.world.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/** The records used from Java: immutability, withers, ids. */
class ModelTest {

    private static final String PILLAR = "entity:00000000-0000-4000-8000-000000000003";

    @Test
    void paramsCannotBeChangedFromOutside() {
        ObjectNode params = JsonNodeFactory.instance.objectNode().put("duration", 1.0);
        ActionInProgress action = new ActionInProgress("wait", params, 0.0, 1.0, Timing.NONE, null);

        params.put("duration", 9.0);
        action.params().put("duration", 7.0);

        assertThat(action.params().get("duration").asDouble()).isEqualTo(1.0);
    }

    @Test
    void withersKeepEverythingElse() {
        Entity pillar = WorldJson.MODEL.fromJson(Fixtures.state("pillar.json"), Entity.class);
        ActionInProgress decay = new ActionInProgress("decay",
                JsonNodeFactory.instance.objectNode().put("duration", 20.0), 3.0, 23.0, Timing.END, 5L);

        Entity damaged = pillar.withHp(97.5);
        Entity busy = damaged.withAction(decay);

        assertThat(damaged.hp()).isEqualTo(97.5);
        assertThat(damaged.radius()).isEqualTo(pillar.radius());
        assertThat(busy.idle()).isFalse();
        assertThat(busy.withAction(null)).isEqualTo(damaged);
        assertThat(pillar).isEqualTo(WorldJson.MODEL.fromJson(Fixtures.state("pillar.json"), Entity.class));
    }

    @Test
    void resourcesCheckTheirIds() {
        Entity pillar = WorldJson.MODEL.fromJson(Fixtures.state("pillar.json"), Entity.class);

        Entity stored = pillar.withId(PILLAR).withVersion(1);
        assertThat(stored.withHp(1.0).version()).isEqualTo(1);
        assertThat(stored.stored()).isTrue();
        assertThat(pillar.stored()).isFalse();
        assertThatThrownBy(() -> pillar.withId("area:00000000-0000-4000-8000-000000000002"))
                .hasMessageContaining("not a well-formed entity id");
        assertThatThrownBy(() -> pillar.withId("entity:00000000-0000-4000-8000-00000000000A"))
                .hasMessageContaining("not a well-formed entity id");
        assertThatThrownBy(() -> pillar.withVersion(0)).hasMessageContaining("version");
        assertThatThrownBy(() -> new Area("r", 0.0).withId("area:nope"))
                .hasMessageContaining("not a well-formed area id");
        assertThatThrownBy(() -> pillar.requireStored()).hasMessageContaining("id: required");
    }
}
