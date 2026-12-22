package com.pessimisticit.scarcity.world.intelligence;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.TestSupport;
import com.pessimisticit.scarcity.world.WorldTest;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Entity;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;

/**
 * An arena's mobs, made by their dens while the player waits, take their turns inside the
 * player's advance (docs/actions.md, "Intelligence services"): a mob the advance made is asked
 * about with its id and first version, so the wait is one advance, not one per spawn.
 * {@code brawler}, and {@code predator} and {@code grazer} as k8s routes them to it until they exist, are a
 * stub that always waits a second.
 */
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ArenaTurnsTest extends WorldTest {

    private static final HttpServer STUB;
    /** The bodies {@code /turn} was posted. */
    private static final ConcurrentLinkedQueue<JsonNode> ASKED = new ConcurrentLinkedQueue<>();
    private static final String WAIT = "{\"actionSpec\":{\"type\":\"wait\",\"params\":{\"duration\":1.0}},"
            + "\"reported\":{\"choices\":[\"wait\"]}}";

    static {
        try {
            STUB = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            STUB.createContext("/api/auth/service-token", ex -> reply(ex,
                    "{\"token\":\"" + TestSupport.serviceToken("world") + "\",\"expiresIn\":900}"));
            STUB.createContext("/turn", ArenaTurnsTest::turn);
            STUB.setExecutor(Executors.newCachedThreadPool());
            STUB.start();
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @DynamicPropertySource
static void intelligence(DynamicPropertyRegistry registry) {
        String base = "http://127.0.0.1:" + STUB.getAddress().getPort();
        for (String principal : List.of("brawler", "predator", "grazer")) {
            registry.add("world.intelligence.services." + principal + ".base-url", () -> base);
            registry.add("world.intelligence.services." + principal + ".range", () -> "8.0");
        }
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
    void theMobsTheDensMakeTakeTheirTurnsInTheSpectatorsAdvance() throws Exception {
        JsonNode made = json(postGame(ARENA, TestSupport.userToken(SUB)));
        String areaId = made.path("area").asText();
        String player = made.path("entity").asText();

        HttpResponse<String> response = postIntent(waitIntent(player, 60.0), TestSupport.userToken(SUB));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);

        // The advance ran to the player's next turn, with no mob's turn left for the dispatcher.
        Area area = (Area) resource(areaId);
        assertThat(area.time()).isEqualTo(60.0);
        assertThat(area.activeEntity().entity()).isEqualTo(player);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM turn_outbox", Long.class)).isZero();

        List<Entity> mobs = children(areaId).stream().filter(entity -> entity.spawner() != null).toList();
        assertThat(mobs).isNotEmpty();
        // Each mob was first asked about as the advance made it: its own id, at version 1.
        Set<String> askedAtFirst = ASKED.stream()
                .filter(node -> node.path("version").asLong() == TurnContexts.FIRST_VERSION)
                .map(node -> node.path("self").path("id").asText())
                .collect(Collectors.toSet());
        assertThat(askedAtFirst).containsAll(mobs.stream().map(Entity::id).toList());
        // Every intent, the player's and the mobs', is in one advance.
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
