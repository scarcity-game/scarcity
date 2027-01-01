package com.pessimisticit.scarcity.chat;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "management.server.port=0",
        "scarcity.chat.admins=Chief, deputy",
        "scarcity.chat.history.cleanup-interval=1h"})
class ChatIntegrationTest extends AbstractChatTest {

    private static final String EMOJI = "\uD83D\uDE00";

    @Autowired
    ChatRoom chatRoom;
    @Autowired
    TransactionTemplate transactions;

    @Test
    void messagesAreReadBackOldestFirst() throws Exception {
        HttpResponse<String> first = post(TOKENS.user("ann"), "hello");
        post(TOKENS.user("bob"), "hi ann");

        assertThat(first.statusCode()).isEqualTo(201);
        JsonNode messages = history(TOKENS.user("cat")).path("messages");
        assertThat(messages.get(0)).isEqualTo(json.readTree(first.body()));
        assertThat(messages.get(0).path("username").asString()).isEqualTo("ann");
        assertThat(Instant.parse(messages.get(0).path("sentAt").asString()))
                .isBetween(Instant.now().minusSeconds(60), Instant.now().plusSeconds(60));
        assertThat(messages.get(1).path("text").asString()).isEqualTo("hi ann");
        assertThat(messages.get(1).path("id").asLong()).isGreaterThan(messages.get(0).path("id").asLong());
    }

    @Test
    void onlyTheNewestHundredAreServed() throws Exception {
        IntStream.rangeClosed(1, 105).forEach(number -> stored("message " + number, Duration.ofMinutes(1)));

        assertThat(texts(TOKENS.user("ann")))
                .isEqualTo(IntStream.rangeClosed(6, 105).mapToObj(number -> "message " + number).toList());
    }

    @Test
    void textIsTrimmedAndTabsAndLineBreaksBecomeSpaces() throws Exception {
        HttpResponse<String> sent = post(TOKENS.user("ann"), " \n one\ttwo\r\nthree\u2028four  \n");

        assertThat(json.readTree(sent.body()).path("text").asString()).isEqualTo("one two three four");
    }

    @Test
    void fiveHundredCodePointsFitAndOneMoreDoesNot() throws Exception {
        assertThat(post(TOKENS.user("ann"), EMOJI.repeat(500)).statusCode()).isEqualTo(201);
        assertThat(post(TOKENS.user("ann"), "  " + "a".repeat(500) + "  ").statusCode()).isEqualTo(201);
        assertThat(post(TOKENS.user("ann"), EMOJI.repeat(501)).statusCode()).isEqualTo(400);
    }

    @Test
    void textThatCannotBeShownAsItIsIsRefused() throws Exception {
        for (String text : List.of("", " \n\t ", "\u200B\u2060", "nul\u0000", "escape\u001B[2J", "\u001Fedge",
                "csi\u009B", "over\u202Eride", "iso\u2067late")) {
            assertThat(post(TOKENS.user("ann"), text).statusCode()).as(json.writeValueAsString(text)).isEqualTo(400);
        }
        for (String body : List.of("{}", "{\"text\":5}", "not json", "",
                // A lone surrogate only gets over the wire escaped.
                "{\"text\":\"lone\\uD800\"}")) {
            assertThat(send("POST", MESSAGES, TOKENS.user("ann"), body).statusCode()).as(body).isEqualTo(400);
        }
        assertThat(texts(TOKENS.user("ann"))).isEmpty();
        // Joiners and right-to-left letters are ordinary text.
        assertThat(post(TOKENS.user("ann"), "\uD83D\uDC69\u200D\uD83D\uDE80 \u05E9\u05DC\u05D5\u05DD").statusCode())
                .isEqualTo(201);
    }

    @Test
    void theSixthMessageInTenSecondsWaitsForTheFirstToAge() throws Exception {
        String token = TOKENS.user("ann");
        for (int i = 0; i < 5; i++) {
            assertThat(post(token, "message " + i).statusCode()).isEqualTo(201);
        }
        jdbc.sql("UPDATE chat.messages SET sent_at = sent_at - interval '7 seconds' WHERE text = 'message 0'")
                .update();

        HttpResponse<String> refused = post(token, "too many");

        assertThat(refused.statusCode()).isEqualTo(429);
        assertThat(refused.headers().firstValue("Retry-After")).hasValue("3");
        assertThat(post(TOKENS.user("bob"), "not limited").statusCode()).isEqualTo(201);
        jdbc.sql("UPDATE chat.messages SET sent_at = sent_at - interval '3 seconds'").update();
        assertThat(post(token, "again").statusCode()).isEqualTo(201);
    }

    @Test
    void parallelPostsDoNotBeatTheLimit() throws Exception {
        String token = TOKENS.user("ann");
        List<Callable<Integer>> posts = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            posts.add(() -> post(token, "at once").statusCode());
        }
        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (Future<Integer> status : executor.invokeAll(posts)) {
                statuses.add(status.get());
            }
        }

        assertThat(statuses).containsOnly(201, 429).filteredOn(status -> status == 201).hasSize(5);
        assertThat(texts(token)).hasSize(5);
    }

    @Test
    void onlyUsersOfAuthGetIn() throws Exception {
        long id = stored("stays", Duration.ZERO);
        for (String[] request : new String[][] {{"GET", MESSAGES, null}, {"POST", MESSAGES, "{\"text\":\"x\"}"},
                {"DELETE", MESSAGES + "/" + id, null}}) {
            assertThat(send(request[0], request[1], null, request[2]).statusCode()).isEqualTo(401);
            assertThat(send(request[0], request[1], TOKENS.from("someone-else"), request[2]).statusCode())
                    .isEqualTo(401);
            assertThat(send(request[0], request[1], TOKENS.service("chief"), request[2]).statusCode()).isEqualTo(403);
        }
        assertThat(texts(TOKENS.user("ann"))).containsExactly("stays");
    }

    @Test
    void anAdminDeletesAndDeletingAgainIsFine() throws Exception {
        long id = stored("rude", Duration.ZERO);
        String admin = TOKENS.user("cHIEF");
        assertThat(history(admin).path("mayDelete").asBoolean()).isTrue();
        assertThat(history(TOKENS.user("deputy")).path("mayDelete").asBoolean()).isTrue();

        assertThat(send("DELETE", MESSAGES + "/" + id, admin, null).statusCode()).isEqualTo(204);
        assertThat(send("DELETE", MESSAGES + "/" + id, admin, null).statusCode()).isEqualTo(204);
        assertThat(texts(admin)).isEmpty();
    }

    @Test
    void anotherUserMayNotDelete() throws Exception {
        long id = stored("stays", Duration.ZERO);
        String other = TOKENS.user("ann");

        assertThat(send("DELETE", MESSAGES + "/" + id, other, null).statusCode()).isEqualTo(403);
        assertThat(history(other).path("mayDelete").asBoolean()).isFalse();
        assertThat(texts(other)).containsExactly("stays");
    }

    @Test
    void messagesOlderThanThirtyDaysAreNeitherServedNorKept() throws Exception {
        stored("expired", Duration.ofDays(30).plusMinutes(1));
        stored("kept", Duration.ofDays(30).minusMinutes(1));

        assertThat(texts(TOKENS.user("ann"))).containsExactly("kept");
        chatRoom.deleteExpired();
        assertThat(jdbc.sql("SELECT text FROM chat.messages").query(String.class).list()).containsExactly("kept");
    }

    @Test
    void aNewAndADeletedMessageGoOutOnTheChatChannel() throws Exception {
        try (ChatListener listener = new ChatListener()) {
            JsonNode sent = json.readTree(post(TOKENS.user("ann"), "hello").body());
            send("DELETE", MESSAGES + "/" + sent.path("id").asLong(), TOKENS.user("chief"), null);

            List<String> frames = listener.await(2);

            ObjectNode added = json.createObjectNode().put("type", "chat");
            added.set("message", sent);
            assertThat(json.readTree(frames.get(0))).isEqualTo(added);
            assertThat(frames.get(1))
                    .isEqualTo("{\"type\":\"chat-deleted\",\"id\":" + sent.path("id").asLong() + "}");
        }
    }

    @Test
    void theLongestMessagesFitInANotification() throws Exception {
        try (ChatListener listener = new ChatListener()) {
            // Four bytes of UTF-8 each; the two that JSON escapes take two.
            for (String text : List.of(EMOJI.repeat(500), "\"\\".repeat(250))) {
                assertThat(post(TOKENS.user("u".repeat(64)), text).statusCode()).isEqualTo(201);
                assertThat(json.readTree(listener.await(1).getFirst()).path("message").path("text").asString())
                        .isEqualTo(text);
            }
        }
    }

    @Test
    void aPostThatRollsBackIsNeitherStoredNorAnnounced() throws Exception {
        try (ChatListener listener = new ChatListener()) {
            transactions.executeWithoutResult(status -> {
                chatRoom.post(new Sender("someone", "someone"), MessageText.of("never"));
                status.setRollbackOnly();
            });
            post(TOKENS.user("ann"), "committed");

            assertThat(listener.await(1)).singleElement().asString().contains("committed");
            assertThat(texts(TOKENS.user("ann"))).containsExactly("committed");
        }
    }
}
