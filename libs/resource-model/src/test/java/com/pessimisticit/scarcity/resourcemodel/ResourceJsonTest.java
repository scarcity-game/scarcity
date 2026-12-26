package com.pessimisticit.scarcity.resourcemodel;

import static com.pessimisticit.scarcity.resourcemodel.Changes.batch;
import static com.pessimisticit.scarcity.resourcemodel.Changes.change;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ResourceJsonTest {

    @Test
    void nullTraceparentIsOmittedAndPresentOneRoundTrips() throws Exception {
        ChangeBatch changeBatch = batch("area:x", List.of(change("entity:y", 3, null)), null);
        assertThat(Json.MAPPER.writeValueAsString(changeBatch)).isEqualTo("{\"area\":\"area:x\",\"changes\":["
                + "{\"resourceKind\":\"entity\",\"id\":\"entity:y\",\"version\":3,\"set\":{}}]}");
        ChangeBatch full = batch("area:x",
                List.of(change("entity:y", 3, Json.MAPPER.createObjectNode().put("x", 1.5))),
                "00-" + "a".repeat(32) + "-" + "b".repeat(16) + "-01");
        String json = Json.MAPPER.writeValueAsString(full);
        assertThat(json).contains("\"x\":1.5").contains("\"traceparent\":\"00-");
        assertThat(Json.MAPPER.readValue(json, ChangeBatch.class)).isEqualTo(full);
    }

    @Test
    void idsMintParseAndMatch() {
        for (ResourceKind kind : ResourceKind.values()) {
            String id = kind.newId();
            assertThat(id).startsWith(kind.prefix() + ":");
            assertThat(ResourceKind.ofId(id)).isEqualTo(kind);
            assertThat(kind.owns(id)).isTrue();
        }
        assertThatThrownBy(() -> ResourceKind.ofId("area:not-a-uuid")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ResourceKind.ofId("nope")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ResourceKind.ofId("zone:" + UUID.randomUUID()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ResourceKind.ofId("")).isInstanceOf(IllegalArgumentException.class);
    }
}
