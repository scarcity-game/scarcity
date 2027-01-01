package com.pessimisticit.scarcity.chat;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/**
 * A stand-in for world's {@code GET /api/world/resources/{id}}: a game made by {@link #newGame} is found, any other id
 * is a 404, unless told to answer something else.
 */
final class StubWorld {

    /** One request: the id asked for and the {@code Authorization} header sent with it. */
    record Call(String id, String authorization) {
    }

    private static final String PREFIX = "/api/world/resources/";

    final List<Call> calls;
    private final Map<String, Integer> statuses;
    private final HttpServer server;

    StubWorld() {
        this.calls = new CopyOnWriteArrayList<>();
        this.statuses = new ConcurrentHashMap<>();
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.createContext(PREFIX, this::handle);
        // A slow answer must not hold back the next.
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
    }

    String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    static String unknownGame() {
        return "game:" + UUID.randomUUID();
    }

    String newGame() {
        String game = unknownGame();
        answer(game, 200);
        return game;
    }

    /** What asking for {@code id} gets from now on; {@code 0}: nothing, until the caller gives up. */
    void answer(String id, int status) {
        statuses.put(id, status);
    }

    long callsFor(String id) {
        return calls.stream().filter(call -> call.id().equals(id)).count();
    }

    private void handle(HttpExchange exchange) throws IOException {
        String id = exchange.getRequestURI().getPath().substring(PREFIX.length());
        calls.add(new Call(id, exchange.getRequestHeaders().getFirst("Authorization")));
        int status = statuses.getOrDefault(id, 404);
        if (status == 0) {
            try {
                Thread.sleep(3000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
            return;
        }
        byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }
}
