package com.pessimisticit.scarcity.resourcemodel;

import static com.pessimisticit.scarcity.resourcemodel.Changes.batch;
import static com.pessimisticit.scarcity.resourcemodel.Changes.change;
import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ObjectNode;

class ChangeNotificationTest extends AbstractDbTest {

    private final BlockingQueue<ChangeBatch> received;

    ChangeNotificationTest() {
        this.received = new LinkedBlockingQueue<>();
    }

    @BeforeEach
    void listen() throws Exception {
        subscriber.addListener(received::add);
        assertThat(subscriber.awaitListening(Duration.ofSeconds(15))).isTrue();
    }


    private ChangeBatch awaitForArea(String area) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 10_000;
        while (System.currentTimeMillis() < deadline) {
            ChangeBatch batch = received.poll(200, TimeUnit.MILLISECONDS);
            if (batch != null && area.equals(batch.area())) {
                return batch;
            }
        }
        throw new AssertionError("no batch for " + area);
    }

    @Test
    void committedBatchArrivesIdentical() throws Exception {
        String area = listenedArea();
        String tp = "00-" + "a".repeat(32) + "-" + "b".repeat(16) + "-01";
        ChangeBatch sent = batch(area, List.of(
                change("entity:1", 7, Json.MAPPER.createObjectNode().put("x", 1.5).put("y", -2.25)),
                change("entity:2", 3, null)), tp);
        tx.executeWithoutResult(entry -> publisher.publish(sent));
        assertThat(awaitForArea(area)).isEqualTo(sent);
    }

    @Test
    void rolledBackBatchNeverArrives() throws Exception {
        String rolled = listenedArea();
        String committed = listenedArea();
        tx.executeWithoutResult(entry -> {
            publisher.publish(batch(rolled, List.of(change("entity:1", 2, null)), null));
            entry.setRollbackOnly();
        });
        tx.executeWithoutResult(entry ->
                publisher.publish(batch(committed, List.of(change("entity:1", 2, null)), null)));
        // notifications of one connection are ordered, so once the later one is here the earlier would be too
        long deadline = System.currentTimeMillis() + 10_000;
        boolean got = false;
        while (!got && System.currentTimeMillis() < deadline) {
            ChangeBatch batch = received.poll(200, TimeUnit.MILLISECONDS);
            assertThat(batch == null || !rolled.equals(batch.area())).isTrue();
            got = batch != null && committed.equals(batch.area());
        }
        assertThat(got).isTrue();
    }

    @Test
    void bigBatchIsSplitIntoSeveralNotificationsUnderTheLimit() throws Exception {
        String area = listenedArea();
        List<ChangeBatch.Change> changes = paddedChanges(300);
        assertPublishedSplitUnderLimit(area, changes, null);
        awaitSplitParts(area, changes);
    }

    private static int countChanges(String payload) {
        try {
            return Json.MAPPER.readValue(payload, ChangeBatch.class).changes().size();
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void childrenAndDeletedArriveIdentical() throws Exception {
        String area = listenedArea();
        ChangeBatch sent = batch(area, List.of(
                change("entity:1", 7, Json.MAPPER.createObjectNode().put("x", 1.5)),
                change("area:p", ResourceKind.AREA, 4, null, List.of("entity:1","entity:2")),
                change("entity:3", ResourceKind.ENTITY, 1, Json.MAPPER.createObjectNode().put("hp", 2.0), List.of()),
                ChangeBatch.Change.deleted("entity:4", ResourceKind.ENTITY)), null);
        tx.executeWithoutResult(entry -> publisher.publish(sent));
        assertThat(awaitForArea(area)).isEqualTo(sent);
    }

    @Test
    void oversizedChangeBecomesAStub() throws Exception {
        String area = listenedArea();
        ObjectNode patch = Json.MAPPER.createObjectNode().put("blob", "z".repeat(9000));
        List<String> children = List.of("entity:a","entity:b");
        tx.executeWithoutResult(entry ->
                publisher.publish(batch(
                        area, List.of(change("entity:big", ResourceKind.ENTITY, 42, patch, children)), null)));
        ChangeBatch batch = awaitForArea(area);
        assertThat(batch.changes()).hasSize(1);
        assertThat(batch.changes().get(0).version()).isEqualTo(42);
        assertThat(batch.changes().get(0).id()).isEqualTo("entity:big");
        assertThat(batch.changes().get(0).json().size()).isEqualTo(3);
        assertThat(batch.changes().get(0).kind()).isEqualTo(ChangeBatch.Change.Kind.STUB);
    }

    @Test
    void splitBatchDeliversDeletedChangesToo() throws Exception {
        String area = listenedArea();
        List<ChangeBatch.Change> changes = paddedChanges(300);
        for (int i = 0; i < changes.size(); i += 10) {
            changes.set(i, ChangeBatch.Change.deleted("entity:" + i, ResourceKind.ENTITY));
        }
        tx.executeWithoutResult(entry -> publisher.publish(batch(area, changes, null)));
        awaitSplitParts(area, changes);
    }

    @Test
    void listenerExceptionDoesNotKillTheThread() throws Exception {
        subscriber.addListener(batch -> {
            throw new IllegalStateException("boom");
        });
        String area = listenedArea();
        tx.executeWithoutResult(entry -> publisher.publish(batch(area, List.of(change("entity:1", 1, null)), null)));
        awaitForArea(area);
        String area2 = listenedArea();
        tx.executeWithoutResult(entry -> publisher.publish(batch(area2, List.of(change("entity:1", 2, null)), null)));
        assertThat(awaitForArea(area2).changes().get(0).version()).isEqualTo(2);
    }

    @Test
    void subscriberReconnectsAfterItsConnectionIsKilled() throws Exception {
        int killed = jdbc.queryForObject("""
                SELECT count(pg_terminate_backend(pid))::int FROM pg_stat_activity
                 WHERE pid <> pg_backend_pid() AND application_name = 'resource-changes-listener'
                """, Integer.class);
        assertThat(killed).isGreaterThanOrEqualTo(1);

        String area = listenedArea();
        long deadline = System.currentTimeMillis() + 20_000;
        ChangeBatch got = null;
        while (got == null && System.currentTimeMillis() < deadline) {
            tx.executeWithoutResult(entry ->
                    publisher.publish(batch(area, List.of(change("entity:r", 9, null)), null)));
            ChangeBatch batch = received.poll(500, TimeUnit.MILLISECONDS);
            if (batch != null && area.equals(batch.area())) {
                got = batch;
            }
        }
        assertThat(got).as("batch after reconnect").isNotNull();
        assertThat(subscriber.awaitListening(Duration.ofSeconds(5))).isTrue();
    }

    @Test
    void splitBatchKeepsLogSeqOnEveryPart() throws Exception {
        String area = listenedArea();
        List<ChangeBatch.Change> changes = paddedChanges(300);
        assertPublishedSplitUnderLimit(area, changes, 99L);
        List<ChangeBatch> parts = awaitSplitParts(area, changes);
        assertThat(parts).allSatisfy(part -> assertThat(part.logSeq()).isEqualTo(99L));
        assertThat(parts).allSatisfy(part -> assertThat(part.fromLogSeq()).isEqualTo(98L));
        assertThat(parts).extracting(ChangeBatch::part)
                .containsExactlyElementsOf(IntStream.rangeClosed(1, parts.size()).boxed().toList());
        assertThat(parts).allSatisfy(part -> assertThat(part.parts()).isEqualTo(parts.size()));
    }

    @Test
    void aBatchThatFitsHasNoPartNumbers() throws Exception {
        String area = listenedArea();
        tx.executeWithoutResult(entry ->
                publisher.publish(batch(area, List.of(change("entity:1", 2, null)), 5L, null)));
        ChangeBatch batch = awaitForArea(area);
        assertThat(batch.part()).isNull();
        assertThat(batch.parts()).isNull();
        assertThat(batch.fromLogSeq()).isEqualTo(4L);
    }

    @Test
    void aReloadIsPublishedThoughItHasNoChanges() throws Exception {
        String area = listenedArea();
        tx.executeWithoutResult(entry -> publisher.publish(ChangeBatch.reload(area, 12L, null)));
        ChangeBatch batch = awaitForArea(area);
        assertThat(batch.reloading()).isTrue();
        assertThat(batch.changes()).isEmpty();
        assertThat(batch.logSeq()).isEqualTo(12L);
    }

    @Test
    void oversizedChangeKeepsLogSeq() throws Exception {
        String area = listenedArea();
        ObjectNode patch = Json.MAPPER.createObjectNode().put("blob", "z".repeat(9000));
        List<String> children = List.of("entity:a","entity:b");
        tx.executeWithoutResult(entry ->
                publisher.publish(batch(
                        area, List.of(change("entity:big", ResourceKind.ENTITY, 42, patch, children)), 7L, null)));
        ChangeBatch batch = awaitForArea(area);
        assertThat(batch.changes()).hasSize(1);
        assertThat(batch.logSeq()).isEqualTo(7L);
        assertThat(batch.changes().get(0).json().size()).isEqualTo(3);
    }

    /** {@code count} updates of entities {@code entity:0..}, each with a 40-byte pad, so a batch of them is split. */
    private static List<ChangeBatch.Change> paddedChanges(int count) {
        List<ChangeBatch.Change> changes = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            changes.add(change("entity:" + i, i + 1, Json.MAPPER.createObjectNode().put("pad", "p".repeat(40))
                    .put("i", i)));
        }
        return changes;
    }

    /**
     * Publishes {@code changes} as one batch and checks the raw notifications: there are several, and each is
     * under the size limit. {@code logSeq} is the batch's log sequence, or null.
     */
    private void assertPublishedSplitUnderLimit(String area, List<ChangeBatch.Change> changes, Long logSeq)
            throws Exception {
        try (RawListener raw = new RawListener(area)) {
            tx.executeWithoutResult(entry -> publisher.publish(batch(area, changes, logSeq, null)));
            List<String> payloads = raw.collect(line -> line.stream().filter(payload -> payload.contains(area))
                    .mapToInt(payload -> countChanges(payload)).sum() >= changes.size());
            assertThat(payloads.size()).isGreaterThan(1);
            assertThat(payloads).allSatisfy(payload -> assertThat(payload.getBytes(StandardCharsets.UTF_8).length)
                    .isLessThan(8000));
        }
    }

    /** Receives the parts of a batch of {@code changes}: there are several, and they concatenate to {@code changes}. */
    private List<ChangeBatch> awaitSplitParts(String area, List<ChangeBatch.Change> changes)
            throws InterruptedException {
        List<ChangeBatch> parts = new ArrayList<>();
        int total = 0;
        while (total < changes.size()) {
            ChangeBatch batch = awaitForArea(area);
            parts.add(batch);
            total += batch.changes().size();
        }
        assertThat(parts.size()).isGreaterThan(1);
        List<ChangeBatch.Change> all = parts.stream().flatMap(batch -> batch.changes().stream()).toList();
        assertThat(all).isEqualTo(changes);
        return parts;
    }
}
