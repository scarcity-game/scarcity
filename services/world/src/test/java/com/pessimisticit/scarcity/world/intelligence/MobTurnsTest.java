package com.pessimisticit.scarcity.world.intelligence;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.TestSupport;
import com.pessimisticit.scarcity.world.WorldTest;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.play.AreaAdvance;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;

/**
 * A mob takes its turns inside the player's advance (docs/actions.md, "Intelligence services"), so a wait
 * is one advance, not one per turn of the mob. {@code brawler} is a stub that always waits a second.
 */
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class MobTurnsTest extends WorldTest {

    private static final HttpServer STUB;
    /** The bodies {@code /turn} was posted. */
    private static final ConcurrentLinkedQueue<JsonNode> ASKED = new ConcurrentLinkedQueue<>();
    /** After any player's by id, so the player is up first. */
    private static final String GOBLIN = "entity:ffffffff-ffff-4fff-bfff-ffffffffffff";
    private static final String WAIT = "{\"actionSpec\":{\"type\":\"wait\",\"params\":{\"duration\":1.0}},"
            + "\"reported\":{\"choices\":[\"wait\"]}}";

    static {
        try {
            STUB = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            STUB.createContext("/api/auth/service-token", ex -> reply(ex,
                    "{\"token\":\"" + TestSupport.serviceToken("world") + "\",\"expiresIn\":900}"));
            STUB.createContext("/turn", MobTurnsTest::turn);
            STUB.setExecutor(Executors.newCachedThreadPool());
            STUB.start();
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @Autowired private AreaAdvance areaAdvance;

    @DynamicPropertySource
    static void intelligence(DynamicPropertyRegistry registry) {
        String base = "http://127.0.0.1:" + STUB.getAddress().getPort();
        registry.add("world.intelligence.services.brawler.base-url", () -> base);
        registry.add("world.intelligence.services.brawler.range", () -> "8.0");
        registry.add("world.intelligence.auth-url", () -> base);
        registry.add("world.intelligence.api-key", () -> "test-key");
        registry.add("world.intelligence.timeout", () -> "2s");
    }

    @AfterEach
    void clear() {
        jdbc.execute("TRUNCATE turn_outbox");
        ASKED.clear();
    }

    @Test
    @Timeout(60)
    void aMobTakesItsTurnsInThePlayersAdvance() throws Exception {
        JsonNode made = json(postGame(DESCENT, TestSupport.userToken(SUB)));
        String areaId = made.path("area").asText();
        String player = made.path("entity").asText();
        withoutMobs(areaId);
        Position beside = entity(player).position();
        tx.executeWithoutResult(_ -> {
            store.create(Prototypes.standard().get("goblin").withPosition(beside).withId(GOBLIN), areaId);
            areaAdvance.refreshQueue(areaId);
        });

        HttpResponse<String> response = postIntent(waitIntent(player, 60.0), TestSupport.userToken(SUB));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);

        // The advance ran to the player's next turn, with no mob's turn left for the dispatcher.
        Area area = (Area) resource(areaId);
        assertThat(area.time()).isEqualTo(60.0);
        assertThat(area.activeEntity().entity()).isEqualTo(player);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM turn_outbox", Long.class)).isZero();

        assertThat(ASKED.stream().filter(node -> GOBLIN.equals(node.path("self").path("id").asText())))
                .as("the goblin was asked each time it was idle").hasSizeGreaterThan(50);
        // Every intent, the player's and the mob's, is in one advance.
        assertThat(jdbc.queryForObject("SELECT count(DISTINCT body->>'advance') FROM area_log "
                + "WHERE area_id = ? AND kind = 'intent'", Long.class, areaId)).isEqualTo(1L);
    }

    private static void turn(HttpExchange ex) throws IOException {
        ASKED.add(JSON.readTree(ex.getRequestBody().readAllBytes()));
        reply(ex, WAIT);
    }

    private static void reply(HttpExchange ex, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(200, bytes.length);
        ex.getResponseBody().write(bytes);
        ex.close();
    }
}
