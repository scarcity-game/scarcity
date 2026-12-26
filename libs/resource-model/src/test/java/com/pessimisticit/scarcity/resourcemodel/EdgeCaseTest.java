package com.pessimisticit.scarcity.resourcemodel;

import static com.pessimisticit.scarcity.resourcemodel.Changes.batch;
import static com.pessimisticit.scarcity.resourcemodel.Changes.change;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.context.SmartLifecycle;
import org.springframework.dao.DataAccessException;
import tools.jackson.databind.node.ObjectNode;

/** Independent edge-case probes: multi-byte payload sizing, hostile filters, stop/start, forward compat. */
class EdgeCaseTest extends AbstractDbTest {


    @Test
    void multiByteUtf8PayloadsNeverExceedPostgresLimitAtAnySize() throws Exception {
        // sweep the patch size so some payloads land right at the 7900/8000 byte boundaries
        List<String> areas = new ArrayList<>();
        for (int n = 2300; n <= 2700; n += 7) {
            areas.add("area:" + unique());
        }
        try (RawListener raw = new RawListener(areas.toArray(String[]::new))) {
            for (int i = 0, n = 2300; n <= 2700; i++, n += 7) {
                String area = areas.get(i);
                ObjectNode patch = Json.MAPPER.createObjectNode().put("s", "日".repeat(n)); // 3 bytes each
                List<ChangeBatch.Change> cs = List.of(change("entity:a", 1, patch), change("entity:b", 2, patch));
                tx.executeWithoutResult(_ -> publisher.publish(batch(area, cs, null)));
            }
            List<String> payloads = raw.collect(batch -> areas.stream()
                    .allMatch(area -> batch.stream().anyMatch(payload -> payload.contains(area))));
            assertThat(payloads.size()).isGreaterThanOrEqualTo(areas.size());
            assertThat(payloads).allSatisfy(payload ->
                    assertThat(payload.getBytes(StandardCharsets.UTF_8).length).isLessThan(8000));
            // every change survives, with its patch or (when it can't fit) at least its version
            for (String area : areas) {
                int seen = payloads.stream().filter(payload -> payload.contains(area)).mapToInt(payload -> {
                    try {
                        return Json.MAPPER.readValue(payload, ChangeBatch.class).changes().size();
                    } catch (Exception e) {
                        throw new AssertionError(e);
                    }
                }).sum();
                assertThat(seen).as(area).isEqualTo(2);
            }
        }
    }

    @Test
    void emptyBatchPublishesNothingAndDoesNotThrow() {
        assertThatCode(() ->
                tx.executeWithoutResult(_ -> publisher.publish(batch("area:" + unique(), List.of(), null))))
                .doesNotThrowAnyException();
    }

    @Test
    void stopThenStartListensAgain() throws Exception {
        BlockingQueue<ChangeBatch> queue = new LinkedBlockingQueue<>();
        subscriber.addListener(queue::add);
        assertThat(subscriber.awaitListening(Duration.ofSeconds(15))).isTrue();
        if (subscriber instanceof SmartLifecycle lifecycle) {
            lifecycle.stop();
            assertThat(lifecycle.isRunning()).isFalse();
            lifecycle.start();
        }
        assertThat(subscriber.awaitListening(Duration.ofSeconds(15))).isTrue();
        String area = listenedArea();
        tx.executeWithoutResult(_ -> publisher.publish(batch(area, List.of(change("entity:1", 1, null)), null)));
        ChangeBatch batch = null;
        long deadline = System.currentTimeMillis() + 10_000;
        while (batch == null && System.currentTimeMillis() < deadline) {
            ChangeBatch x = queue.poll(200, TimeUnit.MILLISECONDS);
            if (x != null && area.equals(x.area())) {
                batch = x;
            }
        }
        assertThat(batch).isNotNull();
    }

    @Test
    void hostileFilterKeysAndValues() {
        String gameId = create(resource(ResourceKind.GAME, "x"), null);
        for (String key : new String[] {"a'b", "a b", "a;b", "", "x".repeat(65), "a\"b", "k\u0000", "日"}) {
            assertThatThrownBy(() -> store.find(ResourceKind.GAME, Map.of(key, "v"), 0, 10))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        for (String value : new String[] {"' OR '1'='1", "x'; DROP TABLE resources;--", "\\", "%", "_", "x\u0000"}) {
            try {
                assertThat(store.find(ResourceKind.GAME, Map.of("name", value), 0, 10).items()
                        .stream().anyMatch(resource -> resource.id().equals(gameId))).isFalse();
            } catch (DataAccessException e) {
                // NUL char rejected by Postgres is acceptable; table must still exist
            }
        }
        assertThat(store.get(gameId)).isPresent();
    }
    @Test
    void unknownFieldInPayloadStillDecodes() throws Exception {
        // forward compatibility: a newer publisher may add a field
        ChangeBatch batch = Json.MAPPER.readValue(
                "{\"area\":\"area:x\",\"changes\":[],\"traceparent\":null,\"extra\":1}", ChangeBatch.class);
        assertThat(batch.area()).isEqualTo("area:x");
    }

    @Test
    void childDeleteBumpsParentOnceAndChildUpdateDoesNot() {
        String gameId = create(resource(ResourceKind.GAME, 1), null);
        long v0 = store.get(gameId).get().version();
        String areaId = create(resource(ResourceKind.AREA, 1), gameId);
        assertThat(store.get(gameId).get().version()).isEqualTo(v0 + 1);
        assertThat(store.get(gameId).get().children()).containsExactly(areaId);
        tx.executeWithoutResult(_ -> store.update(resource(ResourceKind.ofId(areaId), 2).withId(areaId)));
        assertThat(store.get(gameId).get().version()).isEqualTo(v0 + 1);
        assertThat(store.get(areaId).get().version()).isEqualTo(2);
        tx.executeWithoutResult(_ -> store.delete(areaId));
        assertThat(store.get(gameId).get().version()).isEqualTo(v0 + 2);
        assertThat(store.get(gameId).get().children()).isEmpty();
    }
}
