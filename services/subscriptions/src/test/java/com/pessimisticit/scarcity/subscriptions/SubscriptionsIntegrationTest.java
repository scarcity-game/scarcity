package com.pessimisticit.scarcity.subscriptions;

import static com.pessimisticit.scarcity.subscriptions.TestSupport.JSON;
import static com.pessimisticit.scarcity.subscriptions.TestSupport.WORLD;
import static com.pessimisticit.scarcity.subscriptions.TestSupport.areaId;
import static com.pessimisticit.scarcity.subscriptions.TestSupport.entityId;
import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.resourcemodel.ChangeBatch;
import com.pessimisticit.scarcity.resourcemodel.ChangePublisher;
import com.pessimisticit.scarcity.resourcemodel.VersionChecksum;
import com.pessimisticit.scarcity.subscriptions.TestSupport.WsClient;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "management.server.port=0",
        "management.endpoint.health.show-details=always",
        "scarcity.subscriptions.auth-timeout=500ms",
        "scarcity.subscriptions.checksum-interval=2s",
        "scarcity.subscriptions.ping-interval=1s"})
@AutoConfigureMetrics
@AutoConfigureTracing // Boot tests switch metrics export off by default
class SubscriptionsIntegrationTest {

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", TestSupport.POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", TestSupport.POSTGRES::getUsername);
        registry.add("spring.datasource.password", TestSupport.POSTGRES::getPassword);
        registry.add("scarcity.subscriptions.jwks-uri", TestSupport::jwksUri);
        registry.add("scarcity.subscriptions.world-url", WORLD::url);
    }

    @Autowired ChangePublisher publisher;
    @Autowired TransactionTemplate tx;
    @Autowired AreaRegistry registry;
    @LocalServerPort int port;
    @LocalManagementPort int mgmtPort;

    final HttpClient http;

    SubscriptionsIntegrationTest() {
        this.http = HttpClient.newHttpClient();
    }

    HttpResponse<String> get(int serverPort, String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + serverPort + path)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    WsClient subscribedAuthed(String area, long version, Map<String, Long> kids) throws Exception {
        WORLD.area(area, version, kids);
        WsClient s = authed();
        s.send("{\"type\":\"subscribe\",\"area\":\"" + area + "\"}");
        s.awaitType("checksum");
        return s;
    }

    WsClient authed() throws Exception {
        WsClient c = WsClient.connect(port);
        c.auth(TestSupport.validToken());
        assertThat(c.awaitType("ready").path("type").asText()).isEqualTo("ready");
        return c;
    }

    void publish(String area, String entity, long version, double x) {
        ObjectNode patch = JSON.createObjectNode().put("x", x);
        tx.executeWithoutResult(status -> publisher.publish(ChangeBatch.of(area,
                List.of(change(entity, ResourceKind.ENTITY, version, patch)), null, null, null)));
    }

    /** The checksum of {@code versions}, as a {@code checksum} frame carries it. */
    static String checksum(Map<String, Long> versions) {
        return VersionChecksum.hex(VersionChecksum.of(versions));
    }

    /** The next {@code checksum} frame that is the checksum of {@code versions}. */
    JsonNode checksumOf(WsClient client, Map<String, Long> versions) throws Exception {
        String expected = checksum(versions);
        return client.await(frame -> "checksum".equals(frame.path("type").asText())
                && expected.equals(frame.path("checksum").asText()), 8000);
    }

    // ---- boot ----

    @Test
    void readinessIsUpOnceListeningAndNoResourceApiIsServed() throws Exception {
        HttpResponse<String> ready = get(mgmtPort, "/actuator/health/readiness");
        assertThat(ready.statusCode()).isEqualTo(200);
        assertThat(JSON.readTree(ready.body()).path("status").asText()).isEqualTo("UP");
        HttpResponse<String> full = get(mgmtPort, "/actuator/health");
        assertThat(full.body()).contains("changeListener").contains("\"db\"");
        assertThat(get(port, "/resources?type=game").statusCode()).isEqualTo(404);
        assertThat(get(port, "/api/subscriptions/resources?type=game").statusCode()).isEqualTo(404);
        assertThat(get(mgmtPort, "/actuator/prometheus").statusCode()).isEqualTo(200);
    }

    // ---- auth ----

    @Test
    void firstFrameThatIsNotAuthCloses4400() throws Exception {
        WsClient c = WsClient.connect(port);
        c.send("{\"type\":\"subscribe\",\"area\":\"" + areaId(1) + "\"}");
        assertThat(c.awaitClose(5000)).isEqualTo(4400);
        WsClient junk = WsClient.connect(port);
        junk.send("not json");
        assertThat(junk.awaitClose(5000)).isEqualTo(4400);
        WsClient ping = WsClient.connect(port);
        ping.send("{\"type\":\"ping\"}");
        assertThat(ping.awaitClose(5000)).isEqualTo(4400);
    }

    @Test
    void noFrameWithinTheTimeoutCloses4401() throws Exception {
        WsClient c = WsClient.connect(port);
        long start = System.currentTimeMillis();
        assertThat(c.awaitClose(5000)).isEqualTo(4401);
        assertThat(System.currentTimeMillis() - start).isBetween(300L, 3000L);
    }

    @Test
    void badTokensClose4401() throws Exception {
        for (String token : new String[] {"garbage",
                TestSupport.token(TestSupport.OTHER_KEY, "scarcity-auth", 60_000),
                TestSupport.token(TestSupport.KEY, "someone-else", 60_000),
                TestSupport.token(TestSupport.KEY, "scarcity-auth", -5_000)}) {
            WsClient c = WsClient.connect(port);
            c.auth(token);
            assertThat(c.awaitClose(5000)).as(token).isEqualTo(4401);
            assertThat(c.seen).isEmpty();
        }
        WsClient missing = WsClient.connect(port);
        missing.send("{\"type\":\"auth\"}");
        assertThat(missing.awaitClose(5000)).isEqualTo(4401);
    }

    @Test
    void goodTokenGetsReadyWithUserAndUsername() throws Exception {
        WsClient c = WsClient.connect(port);
        c.auth(TestSupport.validToken());
        JsonNode ready = c.next();
        assertThat(ready.path("type").asText()).isEqualTo("ready");
        assertThat(ready.path("user").asText()).isEqualTo("00000000-0000-4000-8000-0000000000aa");
        assertThat(ready.path("username").asText()).isEqualTo("tester");
        Thread.sleep(800); // longer than the 500 ms auth timeout: an authed socket stays open
        assertThat(c.closed.isDone()).isFalse();
    }

    @Test
    void aServiceTokenGetsReadyAsItsPrincipal() throws Exception {
        WsClient c = WsClient.connect(port);
        c.auth(TestSupport.serviceToken("orbital"));
        JsonNode ready = c.next();
        assertThat(ready.path("type").asText()).isEqualTo("ready");
        assertThat(ready.path("user").asText()).isEqualTo("orbital");
        assertThat(ready.path("username").isNull()).isTrue();
        Thread.sleep(800);
        assertThat(c.closed.isDone()).isFalse();
    }

    @Test
    void tokenExpiringSoonClosesWith4401AfterItPasses() throws Exception {
        WsClient c = WsClient.connect(port);
        long start = System.currentTimeMillis();
        c.auth(TestSupport.token(TestSupport.KEY, "scarcity-auth", 2_000)); // JWT exp has 1 s resolution
        assertThat(c.next().path("type").asText()).isEqualTo("ready");
        assertThat(c.awaitClose(5000)).isEqualTo(4401);
        assertThat(System.currentTimeMillis() - start).isGreaterThanOrEqualTo(900L);
    }

    // ---- protocol ----

    @Test
    void subscribeSendsSubscribedThenTheChecksumOfWorldsVersions() throws Exception {
        String area = areaId(10);
        Map<String, Long> kids = new HashMap<>();
        kids.put(entityId(11), 4L);
        kids.put(entityId(12), 7L);
        WORLD.area(area, 3, kids);
        WsClient c = authed();
        String token = TestSupport.validToken();
        c.send("{\"type\":\"subscribe\",\"area\":\"" + area + "\"}");
        JsonNode subscribed = c.next();
        assertThat(subscribed.toString()).isEqualTo("{\"type\":\"subscribed\",\"area\":\"" + area + "\"}");
        JsonNode sum = c.next();
        assertThat(sum.path("type").asText()).isEqualTo("checksum");
        assertThat(sum.path("area").asText()).isEqualTo(area);
        assertThat(sum.has("versions")).isFalse();
        assertThat(sum.path("checksum").asText()).isEqualTo(checksum(Map.of(area, 3L, entityId(11), 4L,
                entityId(12), 7L)));
        assertThat(WORLD.authHeaders).isNotEmpty().allMatch(header -> header.startsWith("Bearer ey"));
        assertThat(token).startsWith("ey");
    }

    @Test
    void theChecksumCoversEveryResourceUnderTheArea() throws Exception {
        String area = areaId(20);
        Map<String, Long> kids = new HashMap<>();
        for (int i = 0; i < 450; i++) {
            kids.put(entityId(1000 + i), (long) i + 1);
        }
        WORLD.area(area, 9, kids);
        WsClient c = authed();
        c.send("{\"type\":\"subscribe\",\"area\":\"" + area + "\"}");
        c.awaitType("subscribed");
        Map<String, Long> all = new HashMap<>(kids);
        all.put(area, 9L);
        assertThat(c.awaitType("checksum").path("checksum").asText()).isEqualTo(checksum(all));
    }

    @Test
    void secondSocketSharesTheAreaWithoutCallingWorldAgain() throws Exception {
        String area = areaId(30);
        WORLD.area(area, 1, Map.of(entityId(31), 1L));
        WsClient a = authed();
        WsClient b = authed();
        a.send("{\"type\":\"subscribe\",\"area\":\"" + area + "\"}");
        a.awaitType("checksum");
        int callsAfterFirst = WORLD.callsFor(area);
        assertThat(callsAfterFirst).isEqualTo(2); // the versions + the area
        b.send("{\"type\":\"subscribe\",\"area\":\"" + area + "\"}");
        assertThat(b.next().path("type").asText()).isEqualTo("subscribed");
        assertThat(b.next().path("type").asText()).isEqualTo("checksum");
        assertThat(WORLD.callsFor(area)).isEqualTo(callsAfterFirst);
    }

    @Test
    void subscribingTwiceIsIdempotent() throws Exception {
        String area = areaId(40);
        WORLD.area(area, 1, Map.of());
        WsClient c = authed();
        String sub = "{\"type\":\"subscribe\",\"area\":\"" + area + "\"}";
        c.send(sub);
        c.send(sub);
        for (int i = 0; i < 2; i++) {
            assertThat(c.next().path("type").asText()).isEqualTo("subscribed");
            assertThat(c.next().path("type").asText()).isEqualTo("checksum");
        }
        publish(area, entityId(41), 2, 1.0);
        c.awaitType("changes");
        Thread.sleep(500);
        // One socket, subscribed twice: still exactly one changes frame.
        assertThat(c.seen.stream().filter(frame -> "changes".equals(frame.path("type").asText()))).hasSize(1);
    }

    @Test
    void unknownAreaIsAnErrorAndNotSubscribed() throws Exception {
        WsClient c = authed();
        c.send("{\"type\":\"subscribe\",\"area\":\"" + areaId(50) + "\"}");
        JsonNode e = c.next();
        assertThat(e.toString()).isEqualTo("{\"type\":\"error\",\"message\":\"unknown area\"}");
        assertThat(registry.hasArea(areaId(50))).isFalse();
        assertThat(c.closed.isDone()).isFalse();
    }

    @Test
    void malformedAreaIdsAreErrors() throws Exception {
        WsClient c = authed();
        for (String frame : new String[] {"{\"type\":\"subscribe\"}", "{\"type\":\"subscribe\",\"area\":\"nope\"}",
                "{\"type\":\"subscribe\",\"area\":42}", "{\"type\":\"subscribe\",\"area\":\"entity:abc\"}",
                "{\"type\":\"subscribe\",\"area\":\"" + entityId(51) + "\"}",
                "{\"type\":\"unsubscribe\",\"area\":\"\"}"}) {
            c.send(frame);
            assertThat(c.next().toString()).as(frame).isEqualTo("{\"type\":\"error\",\"message\":\"invalid area id\"}");
        }
        assertThat(c.closed.isDone()).isFalse();
    }

    @Test
    void worldFailuresBecomeErrorsOrClose() throws Exception {
        WsClient c = authed();
        c.send("{\"type\":\"subscribe\",\"area\":\"" + areaId(TestSupport.StubWorld.BROKEN_AREA) + "\"}");
        JsonNode e = c.next();
        assertThat(e.path("type").asText()).isEqualTo("error");
        assertThat(e.path("message").asText()).contains("500");
        WsClient d = authed();
        d.send("{\"type\":\"subscribe\",\"area\":\"" + areaId(TestSupport.StubWorld.UNAUTHORIZED_AREA) + "\"}");
        assertThat(d.awaitClose(5000)).isEqualTo(4401);
    }

    @Test
    void batchesReachOnlyTheSocketsOfThatAreaAndUpdateTheChecksum() throws Exception {
        String a1 = areaId(60);
        String a2 = areaId(61);
        WORLD.area(a1, 1, Map.of(entityId(62), 1L));
        WORLD.area(a2, 1, Map.of(entityId(63), 1L));
        WsClient s1 = authed();
        WsClient s2 = authed();
        WsClient other = authed();
        s1.send("{\"type\":\"subscribe\",\"area\":\"" + a1 + "\"}");
        s2.send("{\"type\":\"subscribe\",\"area\":\"" + a1 + "\"}");
        other.send("{\"type\":\"subscribe\",\"area\":\"" + a2 + "\"}");
        s1.awaitType("checksum");
        s2.awaitType("checksum");
        other.awaitType("checksum");

        publish(a1, entityId(62), 2, 6.5);
        for (WsClient s : List.of(s1, s2)) {
            JsonNode ch = s.awaitType("changes");
            assertThat(ch.path("area").asText()).isEqualTo(a1);
            assertThat(ch.path("changes")).hasSize(1);
            JsonNode c0 = ch.path("changes").get(0);
            assertThat(c0.path("id").asText()).isEqualTo(entityId(62));
            assertThat(c0.path("resourceKind").asText()).isEqualTo("entity");
            assertThat(c0.path("version").asLong()).isEqualTo(2);
            assertThat(c0.path("set").path("x").asDouble()).isEqualTo(6.5);
        }
        // The next periodic checksum reflects the new version.
        JsonNode d = checksumOf(s1, Map.of(a1, 1L, entityId(62), 2L));
        assertThat(d.path("area").asText()).isEqualTo(a1);
        Thread.sleep(300);
        assertThat(other.seen.stream().filter(frame -> "changes".equals(frame.path("type").asText()))).isEmpty();
        // An older version never lowers the map.
        publish(a1, entityId(62), 1, 0.0);
        s1.awaitType("changes");
        JsonNode d2 = s1.await(frame -> "checksum".equals(frame.path("type").asText()), 8000);
        assertThat(d2.path("checksum").asText()).isEqualTo(checksum(Map.of(a1, 1L, entityId(62), 2L)));
    }

    /**
     * An update: {@code body} as its {@code set}. An area's body without {@code activeEntity} unsets it, as an
     * advance that leaves nobody up does.
     */
    static ChangeBatch.Change change(String id, ResourceKind kind, long version, ObjectNode body) {
        return change(id, kind, version, body, null);
    }

    /** An update with {@code children} as its {@code childrenAdded}. */
    static ChangeBatch.Change change(String id, ResourceKind kind, long version, ObjectNode body,
            List<String> children) {
        List<String> unset = kind == ResourceKind.AREA && !body.has("activeEntity") ? List.of("activeEntity")
                : null;
        return ChangeBatch.Change.update(kind, id, version, body.deepCopy(), unset, children, null);
    }

    void publishChanges(String area, ChangeBatch.Change... changes) {
        tx.executeWithoutResult(status -> publisher.publish(ChangeBatch.of(area, List.of(changes), null, null, null)));
    }

    void publishSeq(String area, String entity, long version, Long logSeq) {
        tx.executeWithoutResult(status -> publisher.publish(ChangeBatch.of(area,
                List.of(change(entity, ResourceKind.ENTITY, version, JSON.createObjectNode().put("x", 1.0))),
                logSeq == null ? null : logSeq - 1, logSeq, null)));
    }

    @Test
    void changesCarryLogSeqOnlyWhenTheBatchHasOne() throws Exception {
        String a = areaId(180);
        WORLD.area(a, 1, Map.of(entityId(181), 1L));
        WsClient s = authed();
        s.send("{\"type\":\"subscribe\",\"area\":\"" + a + "\"}");
        s.awaitType("checksum");
        publishSeq(a, entityId(181), 2, 7L);
        JsonNode c1 = s.awaitType("changes");
        assertThat(c1.path("logSeq").asLong()).isEqualTo(7);
        publishSeq(a, entityId(181), 3, null);
        JsonNode c2 = s.awaitType("changes");
        assertThat(c2.has("logSeq")).isFalse();
    }

    @Test
    void checksumOmitsLogSeqUntilOneIsKnownAndKeepsTheHighest() throws Exception {
        String a = areaId(182);
        WORLD.area(a, 1, Map.of(entityId(183), 1L));
        WsClient s = authed();
        s.send("{\"type\":\"subscribe\",\"area\":\"" + a + "\"}");
        JsonNode d0 = s.awaitType("checksum");
        assertThat(d0.has("logSeq")).isFalse();
        publishSeq(a, entityId(183), 2, null);
        assertThat(checksumOf(s, Map.of(a, 1L, entityId(183), 2L)).has("logSeq")).isFalse();
        publishSeq(a, entityId(183), 3, 9L);
        JsonNode d1 = checksumOf(s, Map.of(a, 1L, entityId(183), 3L));
        assertThat(d1.path("logSeq").asLong()).isEqualTo(9);
        // Split batch:
        publishSeq(a, entityId(183), 4, 9L);
        JsonNode d2 = checksumOf(s, Map.of(a, 1L, entityId(183), 4L));
        assertThat(d2.path("logSeq").asLong()).isEqualTo(9); // logSeq still 9
        // Out of order:
        publishSeq(a, entityId(183), 5, 5L);
        JsonNode d3 = checksumOf(s, Map.of(a, 1L, entityId(183), 5L));
        assertThat(d3.path("logSeq").asLong()).isEqualTo(9); // logSeq still 9
        // Batch without one:
        publishSeq(a, entityId(183), 6, null);
        JsonNode d4 = checksumOf(s, Map.of(a, 1L, entityId(183), 6L));
        assertThat(d4.path("logSeq").asLong()).isEqualTo(9); // logSeq still 9
        // Then:
        publishSeq(a, entityId(183), 7, 10L);
        JsonNode d5 = checksumOf(s, Map.of(a, 1L, entityId(183), 7L));
        assertThat(d5.path("logSeq").asLong()).isEqualTo(10);
    }

    @Test
    void checksumOnSubscribeCarriesTheLogSeqSeenForTheArea() throws Exception {
        String a = areaId(184);
        WORLD.area(a, 1, Map.of(entityId(185), 1L));
        WsClient s1 = authed();
        s1.send("{\"type\":\"subscribe\",\"area\":\"" + a + "\"}");
        s1.awaitType("checksum");
        publishSeq(a, entityId(185), 2, 4L);
        s1.awaitType("changes");
        WsClient s2 = authed();
        s2.send("{\"type\":\"subscribe\",\"area\":\"" + a + "\"}");
        JsonNode d = s2.awaitType("checksum");
        assertThat(d.path("logSeq").asLong()).isEqualTo(4);
    }

    @Test
    void logSeqIsForgottenWhenTheAreaIsRetired() throws Exception {
        String a = areaId(186);
        WORLD.area(a, 1, Map.of(entityId(187), 1L));
        WsClient s = authed();
        s.send("{\"type\":\"subscribe\",\"area\":\"" + a + "\"}");
        s.awaitType("checksum");
        publishSeq(a, entityId(187), 2, 6L);
        s.awaitType("changes");
        s.send("{\"type\":\"unsubscribe\",\"area\":\"" + a + "\"}");
        s.awaitType("unsubscribed");
        assertThat(registry.hasArea(a)).isFalse();
        s.send("{\"type\":\"subscribe\",\"area\":\"" + a + "\"}");
        assertThat(s.awaitType("checksum").has("logSeq")).isFalse();
    }

    @Test
    void createdResourceCountsInTheNextChecksum() throws Exception {
        String a = areaId(170);
        WORLD.area(a, 1, Map.of(entityId(171), 1L));
        WsClient s = authed();
        s.send("{\"type\":\"subscribe\",\"area\":\"" + a + "\"}");
        s.awaitType("checksum");
        publishChanges(a, ChangeBatch.Change.created(entityId(172), ResourceKind.ENTITY, 1));
        assertThat(checksumOf(s, Map.of(a, 1L, entityId(171), 1L, entityId(172), 1L))).isNotNull();
    }

    @Test
    void deletedResourceLeavesTheChecksumAndStaysGone() throws Exception {
        String a = areaId(173);
        WORLD.area(a, 1, Map.of(entityId(174), 1L, entityId(175), 1L));
        WsClient s = authed();
        s.send("{\"type\":\"subscribe\",\"area\":\"" + a + "\"}");
        s.awaitType("checksum");
        publishChanges(a, ChangeBatch.Change.deleted(entityId(174), ResourceKind.ENTITY));
        publishChanges(a, change(entityId(175), ResourceKind.ENTITY, 2, JSON.createObjectNode().put("x", 2.0)));
        assertThat(checksumOf(s, Map.of(a, 1L, entityId(175), 2L))).isNotNull();
        // A later change batch for another resource does not bring it back.
        publishChanges(a, change(entityId(175), ResourceKind.ENTITY, 3, JSON.createObjectNode().put("x", 3.0)));
        assertThat(checksumOf(s, Map.of(a, 1L, entityId(175), 3L))).isNotNull();
    }

    @Test
    void childrenAddedAndDeletedReachTheSocketAsPublishedAndPlainUpdatesHaveNeither() throws Exception {
        String a = areaId(176);
        WORLD.area(a, 1, Map.of(entityId(177), 1L));
        WsClient s = authed();
        s.send("{\"type\":\"subscribe\",\"area\":\"" + a + "\"}");
        s.awaitType("checksum");
        publishChanges(a,
                ChangeBatch.Change.update(ResourceKind.AREA, a, 2, JSON.createObjectNode().put("n", 1), null,
                        List.of(entityId(178)), List.of(entityId(179))),
                ChangeBatch.Change.deleted(entityId(179), ResourceKind.ENTITY));
        JsonNode first = s.awaitType("changes").path("changes");
        assertThat(first).hasSize(2);
        assertThat(first.get(0).path("childrenAdded")).hasSize(1);
        assertThat(first.get(0).path("childrenAdded").get(0).asText()).isEqualTo(entityId(178));
        assertThat(first.get(0).path("childrenRemoved").get(0).asText()).isEqualTo(entityId(179));
        assertThat(first.get(0).has("deleted")).isFalse();
        assertThat(first.get(1).path("deleted").asBoolean()).isTrue();
        assertThat(first.get(1).has("version")).isFalse();
        assertThat(first.get(1).has("x")).isFalse();
        assertThat(first.get(1).has("set")).isFalse();
        publish(a, entityId(177), 2, 1.5);
        JsonNode plain = s.awaitType("changes").path("changes").get(0);
        assertThat(plain.has("childrenAdded")).isFalse();
        assertThat(plain.has("childrenRemoved")).isFalse();
        assertThat(plain.has("deleted")).isFalse();
        assertThat(plain.path("version").asLong()).isEqualTo(2);
    }

    @Test
    void deletedChangeForAnUnknownResourceIsHarmless() throws Exception {
        String a = areaId(180);
        WsClient s = subscribedAuthed(a, 1, Map.of(entityId(181), 1L));
        publishChanges(a, ChangeBatch.Change.deleted(entityId(182), ResourceKind.ENTITY));
        publish(a, entityId(181), 2, 1.0);
        assertThat(checksumOf(s, Map.of(a, 1L, entityId(181), 2L))).isNotNull();
    }

    @Test
    void createThenDeleteInSuccessiveBatchesLeavesNoEntry() throws Exception {
        String a = areaId(183);
        WsClient s = subscribedAuthed(a, 1, Map.of(entityId(184), 1L));
        publish(a, entityId(185), 1, 1.0);
        publishChanges(a, ChangeBatch.Change.deleted(entityId(185), ResourceKind.ENTITY));
        publish(a, entityId(184), 2, 1.0);
        assertThat(checksumOf(s, Map.of(a, 1L, entityId(184), 2L))).isNotNull();
    }

    @Test
    void anAreaListenedToAgainAfterItsLastSocketLeftGetsItsBatches() throws Exception {
        String area = areaId(190);
        WORLD.area(area, 1, Map.of(entityId(191), 1L));
        WsClient c = authed();
        c.send("{\"type\":\"subscribe\",\"area\":\"" + area + "\"}");
        c.awaitType("checksum");
        c.send("{\"type\":\"unsubscribe\",\"area\":\"" + area + "\"}");
        c.awaitType("unsubscribed");
        assertThat(registry.hasArea(area)).isFalse();
        Thread.sleep(200); // the UNLISTEN goes out on the next poll
        c.send("{\"type\":\"subscribe\",\"area\":\"" + area + "\"}");
        c.awaitType("checksum");
        publish(area, entityId(191), 2, 1.0);
        assertThat(c.awaitType("changes").path("area").asText()).isEqualTo(area);
    }

    @Test
    void unsubscribeStopsChangesAndPingGetsPong() throws Exception {
        String area = areaId(70);
        WORLD.area(area, 1, Map.of(entityId(71), 1L));
        WsClient c = authed();
        c.send("{\"type\":\"subscribe\",\"area\":\"" + area + "\"}");
        c.awaitType("checksum");
        c.send("{\"type\":\"unsubscribe\",\"area\":\"" + area + "\"}");
        assertThat(c.awaitType("unsubscribed").path("area").asText()).isEqualTo(area);
        publish(area, entityId(71), 2, 1.0);
        c.send("{\"type\":\"ping\"}");
        assertThat(c.awaitType("pong").toString()).isEqualTo("{\"type\":\"pong\"}");
        Thread.sleep(500);
        assertThat(c.seen.stream().filter(frame -> "changes".equals(frame.path("type").asText()))).isEmpty();
        assertThat(registry.hasArea(area)).isFalse();
    }

    @Test
    void unknownTypeAndMalformedFramesAreErrorsAfterAuth() throws Exception {
        WsClient c = authed();
        c.send("{\"type\":\"dance\"}");
        assertThat(c.next().toString()).isEqualTo("{\"type\":\"error\",\"message\":\"unknown type\"}");
        c.send("{\"nothing\":1}");
        assertThat(c.next().path("message").asText()).isEqualTo("unknown type");
        c.send("[1,2");
        assertThat(c.next().path("type").asText()).isEqualTo("error");
        c.send("{\"type\":\"auth\",\"token\":\"x\"}");
        assertThat(c.next().path("type").asText()).isEqualTo("error");
        c.send("{\"type\":\"ping\"}");
        assertThat(c.awaitType("pong")).isNotNull();
    }

    @Test
    void closingOneSocketLeavesTheOtherReceivingBatches() throws Exception {
        String area = areaId(80);
        WORLD.area(area, 1, Map.of(entityId(81), 1L));
        WsClient a = authed();
        WsClient b = authed();
        a.send("{\"type\":\"subscribe\",\"area\":\"" + area + "\"}");
        b.send("{\"type\":\"subscribe\",\"area\":\"" + area + "\"}");
        a.awaitType("checksum");
        b.awaitType("checksum");
        a.ws.sendClose(1000, "bye").get(5, TimeUnit.SECONDS);
        assertThat(a.awaitClose(5000)).isEqualTo(1000);
        publish(area, entityId(81), 2, 2.0);
        assertThat(b.awaitType("changes").path("changes").get(0).path("version").asLong()).isEqualTo(2);
        publish(area, entityId(81), 3, 3.0);
        assertThat(b.await(frame -> "changes".equals(frame.path("type").asText())
                && frame.path("changes").get(0).path("version").asLong() == 3, 5000)).isNotNull();
        // Last socket leaves: the area's map is dropped.
        b.ws.sendClose(1000, "bye").get(5, TimeUnit.SECONDS);
        long deadline = System.currentTimeMillis() + 5000;
        while (registry.hasArea(area) && System.currentTimeMillis() < deadline) {
            Thread.sleep(50);
        }
        assertThat(registry.hasArea(area)).isFalse();
    }

    @Test
    void oversizedFrameClosesTheSocket() throws Exception {
        WsClient c = authed();
        c.send("{\"type\":\"ping\",\"pad\":\"" + "x".repeat(70_000) + "\"}");
        assertThat(c.awaitClose(5000)).isEqualTo(1009);
    }

    @Test
    void serverSendsWebSocketPings() throws Exception {
        WsClient c = authed();
        long deadline = System.currentTimeMillis() + 5000;
        while (c.pings.get() == 0 && System.currentTimeMillis() < deadline) {
            Thread.sleep(50);
        }
        assertThat(c.pings.get()).isPositive();
    }

    // ---- turns (#148) ----

    static final String USER_SUB = "00000000-0000-4000-8000-0000000000aa";

    /**
     * An area state whose queue is (entity, controller, since) triples: the first is {@code up},
     * the rest {@code pending}. None: nobody is up.
     */
    static ObjectNode queue(Object... entries) {
        ObjectNode state = JSON.createObjectNode().put("time", 12.0);
        var pending = state.putArray("pending");
        for (int i = 0; i < entries.length; i += 3) {
            ObjectNode turn = JSON.createObjectNode().put("entity", (String) entries[i])
                    .<ObjectNode>set("controller", JSON.valueToTree(entries[i + 1]))
                    .put("since", (Double) entries[i + 2]);
            if (i == 0) {
                state.set("activeEntity", turn);
            } else {
                pending.add(turn);
            }
        }
        return state;
    }

    /** In world's key order; a Map.of's order changes from one JVM to the next, and the frames golden pins it. */
    static Map<String, String> service(String principal) {
        Map<String, String> controller = new LinkedHashMap<>();
        controller.put("kind", "service");
        controller.put("principal", principal);
        return controller;
    }

    static Map<String, String> user(String sub) {
        Map<String, String> controller = new LinkedHashMap<>();
        controller.put("kind", "user");
        controller.put("sub", sub);
        return controller;
    }

    WsClient authedWith(String token) throws Exception {
        WsClient c = WsClient.connect(port);
        c.auth(token);
        assertThat(c.awaitType("ready").path("type").asText()).isEqualTo("ready");
        return c;
    }

    List<JsonNode> turnFrames(WsClient client) {
        return client.seen.stream().filter(frame -> "turn".equals(frame.path("type").asText())).toList();
    }

    @Test
    void onSubscribeOnlyTheControllerOfTheEntityThatIsUpGetsATurn() throws Exception {
        String a = areaId(300);
        String orbiter = entityId(301);
        String hero = entityId(302);
        WORLD.area(a, 4, Map.of(orbiter, 7L, hero, 2L),
                queue(orbiter, service("orbital"), 12.0, hero, user(USER_SUB), 12.5));
        WsClient orbital = authedWith(TestSupport.serviceToken("orbital"));
        WsClient player = authed();
        WsClient stranger = authedWith(TestSupport.serviceToken("stranger"));
        for (WsClient s : List.of(orbital, player, stranger)) {
            s.send("{\"type\":\"subscribe\",\"area\":\"" + a + "\"}");
            s.awaitType("checksum");
        }

        JsonNode t = orbital.awaitType("turn");
        assertThat(t.path("area").asText()).isEqualTo(a);
        assertThat(t.path("entity").asText()).isEqualTo(orbiter);
        assertThat(t.path("version").asLong()).isEqualTo(7);
        assertThat(t.path("since").asDouble()).isEqualTo(12.0);
        Thread.sleep(300);
        assertThat(turnFrames(orbital)).allMatch(frame -> frame.path("entity").asText().equals(orbiter));
        // The hero is pending: its player hears nothing until it is up.
        assertThat(turnFrames(player)).isEmpty();
        assertThat(turnFrames(stranger)).isEmpty();
    }

    @Test
    void aUserWhoseSubIsAPrincipalNameIsNotThatService() throws Exception {
        String a = areaId(310);
        String orbiter = entityId(311);
        WORLD.area(a, 1, Map.of(orbiter, 1L), queue(orbiter, user("orbital"), 0.0));
        WsClient orbital = authedWith(TestSupport.serviceToken("orbital"));
        orbital.send("{\"type\":\"subscribe\",\"area\":\"" + a + "\"}");
        orbital.awaitType("checksum");
        Thread.sleep(300);
        assertThat(turnFrames(orbital)).isEmpty();
    }

    @Test
    void aBatchThatCarriesTheAreaSendsTheNewTurnAfterTheChanges() throws Exception {
        String a = areaId(320);
        String orbiter = entityId(321);
        WORLD.area(a, 1, Map.of(orbiter, 1L), queue());
        WsClient orbital = authedWith(TestSupport.serviceToken("orbital"));
        WsClient player = authed();
        for (WsClient s : List.of(orbital, player)) {
            s.send("{\"type\":\"subscribe\",\"area\":\"" + a + "\"}");
            s.awaitType("checksum");
        }
        Thread.sleep(200);
        assertThat(turnFrames(orbital)).isEmpty();

        // An advance: the orbiter changed (v2) and is up again at 14.
        publishChanges(a,
                change(a, ResourceKind.AREA, 2, queue(orbiter, service("orbital"), 14.0)),
                change(orbiter, ResourceKind.ENTITY, 2, JSON.createObjectNode().put("x", 1.0)));
        orbital.awaitType("changes");
        JsonNode t = orbital.awaitType("turn");
        assertThat(t.path("entity").asText()).isEqualTo(orbiter);
        assertThat(t.path("version").asLong()).isEqualTo(2);
        assertThat(t.path("since").asDouble()).isEqualTo(14.0);
        List<String> order = orbital.seen.stream().map(frame -> frame.path("type").asText())
                .filter(type -> type.equals("changes") || type.equals("turn")).toList();
        assertThat(order).startsWith("changes", "turn");

        // An older area version doesn't replace who is up: the next checksum still repeats 14.0.
        publishChanges(a, change(a, ResourceKind.AREA, 1, queue()));
        orbital.awaitType("changes");
        orbital.await(frame -> "checksum".equals(frame.path("type").asText()), 8000);
        assertThat(orbital.awaitType("turn").path("since").asDouble()).isEqualTo(14.0);
        assertThat(turnFrames(player)).isEmpty();

        // The orbiter acted, and the player's hero is up now: its turn goes to the player.
        String hero = entityId(322);
        publishChanges(a,
                change(a, ResourceKind.AREA, 3, queue(hero, user(USER_SUB), 15.0)),
                change(hero, ResourceKind.ENTITY, 4, JSON.createObjectNode().put("x", 2.0)));
        JsonNode h = player.awaitType("turn");
        assertThat(h.path("entity").asText()).isEqualTo(hero);
        assertThat(h.path("version").asLong()).isEqualTo(4);
        assertThat(h.path("since").asDouble()).isEqualTo(15.0);
    }

    @Test
    void theTurnIsRepeatedWithEveryPeriodicChecksum() throws Exception {
        String a = areaId(330);
        String orbiter = entityId(331);
        WORLD.area(a, 1, Map.of(orbiter, 5L), queue(orbiter, service("orbital"), 3.0));
        WsClient orbital = authedWith(TestSupport.serviceToken("orbital"));
        orbital.send("{\"type\":\"subscribe\",\"area\":\"" + a + "\"}");
        orbital.awaitType("turn");
        // checksum-interval is 2s: the next checksum is followed by the same turn.
        orbital.await(frame -> "checksum".equals(frame.path("type").asText()), 8000);
        JsonNode again = orbital.awaitType("turn");
        assertThat(again.path("entity").asText()).isEqualTo(orbiter);
        assertThat(again.path("version").asLong()).isEqualTo(5);
    }

    // ---- the turn feed (#170) ----

    List<String> subscribedAreas(WsClient client) {
        return client.seen.stream().filter(frame -> "subscribed".equals(frame.path("type").asText()) && frame.has("area"))
                .map(frame -> frame.path("area").asText()).toList();
    }

    @Test
    void theTurnFeedJoinsEveryAreaTheSocketIsUpInAndNoOther() throws Exception {
        String mine = areaId(400);
        String theirs = areaId(401);
        String mouse = entityId(402);
        String orbiter = entityId(403);
        WORLD.area(mine, 3, Map.of(mouse, 6L), queue(mouse, service("microbe-a"), 2.0));
        WORLD.area(theirs, 1, Map.of(orbiter, 1L), queue(orbiter, service("orbital"), 0.0));
        WsClient microbe = authedWith(TestSupport.serviceToken("microbe-a"));
        microbe.send("{\"type\":\"subscribe\",\"turns\":true}");

        JsonNode feed = microbe.awaitType("subscribed");
        assertThat(feed.path("turns").asBoolean()).isTrue();
        assertThat(feed.has("area")).isFalse();
        JsonNode t = microbe.awaitType("turn");
        assertThat(t.path("area").asText()).isEqualTo(mine);
        assertThat(t.path("entity").asText()).isEqualTo(mouse);
        assertThat(t.path("version").asLong()).isEqualTo(6);
        Thread.sleep(300);
        assertThat(subscribedAreas(microbe)).containsExactly(mine);
        assertThat(turnFrames(microbe)).allMatch(frame -> frame.path("area").asText().equals(mine));
    }

    @Test
    void theTurnFeedLeavesOutTheAreasOfAClosedGame() throws Exception {
        String open = areaId(410);
        String idle = areaId(411);
        String closed = areaId(412);
        String idleGame = "game:00000000-0000-4000-8000-000000000411";
        String closedGame = "game:00000000-0000-4000-8000-000000000412";
        WORLD.gameOf.put(idle, idleGame);
        WORLD.gameStatus.put(idleGame, "idle");
        WORLD.gameOf.put(closed, closedGame);
        WORLD.gameStatus.put(closedGame, "closed");
        for (String a : List.of(open, idle, closed)) {
            String mouse = entityId(Integer.parseInt(a.substring(a.length() - 3)) + 10);
            WORLD.area(a, 1, Map.of(mouse, 1L), queue(mouse, service("microbe-c"), 1.0));
        }
        WsClient microbe = authedWith(TestSupport.serviceToken("microbe-c"));
        microbe.send("{\"type\":\"subscribe\",\"turns\":true}");

        microbe.awaitType("turn");
        microbe.awaitType("turn");
        Thread.sleep(300);
        assertThat(subscribedAreas(microbe)).containsExactlyInAnyOrder(open, idle);
        assertThat(turnFrames(microbe)).noneMatch(frame -> frame.path("area").asText().equals(closed));
    }

    // ---- wire format ----

    /** The first frame of {@code type} the socket received, as sent; waits for one if none came yet. */
    static String first(WsClient client, String type) throws Exception {
        if (client.seen.stream().noneMatch(frame -> type.equals(frame.path("type").asText()))) {
            client.awaitType(type);
        }
        for (int i = 0; i < client.seen.size(); i++) {
            if (type.equals(client.seen.get(i).path("type").asText())) {
                return client.raw.get(i);
            }
        }
        throw new AssertionError("no " + type + " frame");
    }

    /**
     * One frame of each type (docs/websocket.md), byte for byte ({@link Golden}). The first of
     * each type is kept, so a periodic checksum arriving in between changes nothing. See
     * {@link Golden} for a changed line.
     */
    @Test
    void everyFrameTypeIsSentAsItsGolden() throws Exception {
        String a = areaId(500);
        String orbiter = entityId(501);
        WORLD.area(a, 3, Map.of(orbiter, 7L), queue(orbiter, service("orbital"), 12.5));
        WsClient player = WsClient.connect(port);
        player.auth(TestSupport.validToken());
        WsClient orbital = authedWith(TestSupport.serviceToken("orbital"));
        WsClient feed = authedWith(TestSupport.serviceToken("orbital"));
        List<String> lines = new ArrayList<>();
        lines.add(first(player, "ready"));
        lines.add(first(orbital, "ready"));

        orbital.send("{\"type\":\"subscribe\",\"area\":\"" + a + "\"}");
        lines.add(first(orbital, "subscribed"));
        lines.add(first(orbital, "checksum"));
        lines.add(first(orbital, "turn"));
        feed.send("{\"type\":\"subscribe\",\"turns\":true}");
        lines.add(first(feed, "subscribed"));

        tx.executeWithoutResult(status -> publisher.publish(ChangeBatch.of(a, List.of(
                ChangeBatch.Change.update(ResourceKind.AREA, a, 4, queue(orbiter, service("orbital"), 14.0), null,
                        List.of(entityId(503)), List.of(entityId(502))),
                change(orbiter, ResourceKind.ENTITY, 8, JSON.createObjectNode().put("x", 1.25).put("hp", 1.0E-7)),
                ChangeBatch.Change.created(entityId(503), ResourceKind.ENTITY, 1),
                ChangeBatch.Change.deleted(entityId(502), ResourceKind.ENTITY)),
                8810L, 8813L, "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01")));
        lines.add(first(orbital, "changes"));
        tx.executeWithoutResult(status -> publisher.publish(ChangeBatch.reload(a, 8820L,
                "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01")));
        lines.add(first(orbital, "reload"));
        orbital.send("{\"type\":\"ping\"}");
        lines.add(first(orbital, "pong"));
        orbital.send("{\"type\":\"dance\"}");
        lines.add(first(orbital, "error"));
        orbital.send("{\"type\":\"unsubscribe\",\"area\":\"" + a + "\"}");
        lines.add(first(orbital, "unsubscribed"));

        Golden.assertLines("frames.jsonl", lines);
    }

    @Test
    void anAreaMadeLaterIsJoinedFromTheBatchThatPutsTheSocketsEntityUp() throws Exception {
        WsClient microbe = authedWith(TestSupport.serviceToken("microbe-b"));
        microbe.send("{\"type\":\"subscribe\",\"turns\":true}");
        microbe.awaitType("subscribed");
        Thread.sleep(200);
        assertThat(subscribedAreas(microbe)).isEmpty();

        // A level is made and warmed up: its first batch has the mouse up.
        String level = areaId(410);
        String mouse = entityId(411);
        ObjectNode up = queue(mouse, service("microbe-b"), 0.0);
        WORLD.area(level, 1, Map.of(mouse, 1L), up);
        publishChanges(level, change(level, ResourceKind.AREA, 1, up), change(mouse, ResourceKind.ENTITY, 1,
                JSON.createObjectNode().put("x", 1.0)));

        JsonNode t = microbe.awaitType("turn");
        assertThat(t.path("area").asText()).isEqualTo(level);
        assertThat(t.path("entity").asText()).isEqualTo(mouse);
        assertThat(subscribedAreas(microbe)).containsExactly(level);

        // Someone else's turn in another area joins nothing.
        String other = areaId(412);
        String orbiter = entityId(413);
        WORLD.area(other, 1, Map.of(orbiter, 1L), queue(orbiter, service("orbital"), 0.0));
        publishChanges(other, change(other, ResourceKind.AREA, 1, queue(orbiter, service("orbital"), 0.0)));
        Thread.sleep(300);
        assertThat(subscribedAreas(microbe)).containsExactly(level);
    }

    @Test
    void unsubscribingTheFeedLeavesTheAreasItJoined() throws Exception {
        String a = areaId(420);
        String mouse = entityId(421);
        WORLD.area(a, 1, Map.of(mouse, 1L), queue(mouse, service("microbe-c"), 0.0));
        WsClient microbe = authedWith(TestSupport.serviceToken("microbe-c"));
        microbe.send("{\"type\":\"subscribe\",\"turns\":true}");
        microbe.awaitType("turn");

        microbe.send("{\"type\":\"unsubscribe\",\"turns\":true}");
        JsonNode bye = microbe.awaitType("unsubscribed");
        assertThat(bye.path("turns").asBoolean()).isTrue();
        int before = microbe.seen.size();
        publish(a, mouse, 2, 3.0);
        Thread.sleep(300);
        assertThat(microbe.seen.subList(before, microbe.seen.size()))
                .noneMatch(frame -> "changes".equals(frame.path("type").asText()));
    }

    @Test
    void aReloadReadsTheAreaAgainAndSendsTheReloadThenTheTurn() throws Exception {
        String a = areaId(430);
        String orbiter = entityId(431);
        WORLD.area(a, 1, Map.of(orbiter, 1L), queue());
        String token = TestSupport.serviceToken("orbital");
        WsClient orbital = authedWith(token);
        orbital.send("{\"type\":\"subscribe\",\"area\":\"" + a + "\"}");
        orbital.awaitType("checksum");
        // Count only this subscriber's reads: open turn-feed clients of earlier tests join the reloaded
        // area asynchronously, with their own tokens.
        int calls = WORLD.callsFor(a, token);

        // A crossing: world now has a new entity up in the area, and publishes a reload.
        String hero = entityId(432);
        WORLD.area(a, 3, Map.of(orbiter, 1L, hero, 5L), queue(hero, service("orbital"), 4.0));
        tx.executeWithoutResult(status -> publisher.publish(ChangeBatch.reload(a, 21L, null)));

        JsonNode reload = orbital.awaitType("reload");
        assertThat(reload.path("area").asText()).isEqualTo(a);
        assertThat(reload.path("logSeq").asLong()).isEqualTo(21);
        JsonNode t = orbital.awaitType("turn");
        assertThat(t.path("entity").asText()).isEqualTo(hero);
        assertThat(t.path("version").asLong()).isEqualTo(5);
        assertThat(WORLD.callsFor(a, token)).as("the versions and the area, read again").isEqualTo(calls + 2);
        assertThat(checksumOf(orbital, Map.of(a, 3L, orbiter, 1L, hero, 5L)).path("logSeq").asLong())
                .isEqualTo(21);
    }

    @Test
    void theTurnFeedJoinsANewLevelFromItsReload() throws Exception {
        WsClient microbe = authedWith(TestSupport.serviceToken("microbe-d"));
        microbe.send("{\"type\":\"subscribe\",\"turns\":true}");
        microbe.awaitType("subscribed");
        Thread.sleep(200);

        String level = areaId(440);
        String mouse = entityId(441);
        WORLD.area(level, 1, Map.of(mouse, 1L), queue(mouse, service("microbe-d"), 0.0));
        tx.executeWithoutResult(status -> publisher.publish(ChangeBatch.reload(level, 3L, null)));

        JsonNode t = microbe.awaitType("turn");
        assertThat(t.path("area").asText()).isEqualTo(level);
        assertThat(t.path("entity").asText()).isEqualTo(mouse);
        assertThat(subscribedAreas(microbe)).containsExactly(level);
    }

    @Test
    void aBatchThisServiceMissedMakesItReadTheAreaAgain() throws Exception {
        String a = areaId(450);
        String mouse = entityId(451);
        WORLD.area(a, 1, Map.of(mouse, 1L));
        WORLD.logSeqs.put(a, 10L);
        WsClient s = authed();
        s.send("{\"type\":\"subscribe\",\"area\":\"" + a + "\"}");
        assertThat(s.awaitType("checksum").path("logSeq").asLong()).isEqualTo(10);
        int calls = WORLD.callsFor(a);

        // Batch 10 -> 11 never reached this service; world has the mouse at 3 by now. 11 -> 12 arrives.
        WORLD.area(a, 1, Map.of(mouse, 3L));
        publishSeq(a, mouse, 3, 12L);
        s.awaitType("changes");

        assertThat(WORLD.callsFor(a)).as("read again").isEqualTo(calls + 2);
        assertThat(checksumOf(s, Map.of(a, 1L, mouse, 3L))).isNotNull();
    }

    // ---- the socket's area (docs/websocket.md, "Endpoint") ----

    @Test
    void aSocketForAnAreaSubscribesToItAndNoOther() throws Exception {
        String area = areaId(600);
        WORLD.area(area, 1, Map.of(entityId(601), 2L));
        WsClient c = WsClient.connect(port, area);
        c.auth(TestSupport.validToken());
        c.awaitType("ready");
        c.send("{\"type\":\"subscribe\",\"area\":\"" + areaId(610) + "\"}");
        assertThat(c.next().toString()).isEqualTo("{\"type\":\"error\",\"message\":\"not this socket's area\"}");
        assertThat(registry.hasArea(areaId(610))).isFalse();
        c.send("{\"type\":\"subscribe\",\"turns\":true}");
        assertThat(c.next().toString())
                .isEqualTo("{\"type\":\"error\",\"message\":\"the turn feed needs a socket with no area\"}");
        c.send("{\"type\":\"subscribe\",\"area\":\"" + area + "\"}");
        assertThat(c.next().toString()).isEqualTo("{\"type\":\"subscribed\",\"area\":\"" + area + "\"}");
        assertThat(c.closed.isDone()).isFalse();
    }
}
