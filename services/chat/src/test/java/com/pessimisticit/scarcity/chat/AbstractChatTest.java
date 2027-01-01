package com.pessimisticit.scarcity.chat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.postgresql.PGConnection;
import org.postgresql.PGNotification;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** One real Postgres (as in prod), JWKS and stub world for the test JVM; each test starts with empty rooms. */
abstract class AbstractChatTest {

    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(DockerImageName.parse("postgres:18.6"));
    static final Tokens TOKENS = new Tokens();
    static final StubWorld WORLD = new StubWorld();
    static final String GAME = WORLD.newGame();
    static final String MESSAGES = messages(GAME);

    static {
        POSTGRES.start();
    }

    static String messages(String game) {
        return "/api/chat/games/" + game + "/messages";
    }

    @LocalServerPort
    int port;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    ObjectMapper json;

    final HttpClient http;

    AbstractChatTest() {
        this.http = HttpClient.newHttpClient();
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri", TOKENS::jwksUri);
        registry.add("scarcity.chat.world.url", WORLD::url);
        registry.add("scarcity.chat.world.read-timeout", () -> "1s");
    }

    @BeforeEach
    void emptyRoom() {
        jdbc.sql("DELETE FROM chat.messages").update();
    }

    HttpResponse<String> send(String method, String path, String token, String body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body))
                .header("Content-Type", "application/json");
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    HttpResponse<String> post(String token, String text) throws Exception {
        return send("POST", MESSAGES, token, body(text));
    }

    HttpResponse<String> edit(String token, long id, String text) throws Exception {
        return send("PUT", MESSAGES + "/" + id, token, body(text));
    }

    HttpResponse<String> delete(String token, long id) throws Exception {
        return send("DELETE", MESSAGES + "/" + id, token, null);
    }

    HttpResponse<String> historyOf(String token, long id) throws Exception {
        return send("GET", MESSAGES + "/" + id + "/history", token, null);
    }

    /** The message a request answered with. */
    JsonNode answer(HttpResponse<String> response) {
        return json.readTree(response.body());
    }

    private String body(String text) {
        return json.createObjectNode().put("text", text).toString();
    }

    JsonNode history(String token) throws Exception {
        return json.readTree(send("GET", MESSAGES, token, null).body());
    }

    List<String> texts(String token) throws Exception {
        return history(token).path("messages").valueStream().map(message -> message.path("text").asString()).toList();
    }

    /** A message of someone's stored {@code age} ago in {@link #GAME}, without going through the service. */
    long stored(String text, Duration age) {
        return stored(GAME, text, age);
    }

    long stored(String game, String text, Duration age) {
        return jdbc.sql("WITH message AS (INSERT INTO chat.messages (game_id, user_id, speaker, revision, sent_at) "
                        + "VALUES (?, 'someone', 'someone', 1, now() - make_interval(secs => ?)) "
                        + "RETURNING id, revision, user_id, sent_at) "
                        + "INSERT INTO chat.revisions (message_id, revision, user_id, text, written_at) "
                        + "SELECT id, revision, user_id, ?, sent_at FROM message RETURNING message_id")
                .params(game, (double) age.toSeconds(), text)
                .query(Long.class)
                .single();
    }

    /** A {@code LISTEN chat} connection, as subscriptions has one. */
    static final class ChatListener implements AutoCloseable {
        private final Connection connection;

        ChatListener() throws SQLException {
            connection = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(),
                    POSTGRES.getPassword());
            try (Statement statement = connection.createStatement()) {
                statement.execute("LISTEN chat");
            }
        }

        /** The payloads that arrive until there are {@code count} of them, or 10 s pass. */
        List<String> await(int count) throws SQLException {
            List<String> payloads = new ArrayList<>();
            long deadline = System.currentTimeMillis() + 10_000;
            while (payloads.size() < count && System.currentTimeMillis() < deadline) {
                PGNotification[] notifications = connection.unwrap(PGConnection.class).getNotifications(100);
                if (notifications != null) {
                    for (PGNotification notification : notifications) {
                        payloads.add(notification.getParameter());
                    }
                }
            }
            return payloads;
        }

        @Override
        public void close() throws SQLException {
            connection.close();
        }
    }
}
