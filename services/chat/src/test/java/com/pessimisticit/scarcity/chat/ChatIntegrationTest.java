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
        assertThat(messages.get(0).path("speaker").asString()).isEqualTo("ann");
        assertThat(Instant.parse(messages.get(0).path("sentAt").asString()))
                .isBetween(Instant.now().minusSeconds(60), Instant.now().plusSeconds(60));
        assertThat(messages.get(1).path("text").asString()).isEqualTo("hi ann");
        assertThat(messages.get(1).path("id").asLong()).isGreaterThan(messages.get(0).path("id").asLong());
    }

    @Test
    void onlyTheNewestHundredAreServed() throws Exception {
        IntStream.rangeClosed(1, 105).forEach(number -> stored("message " + number, Duration.ofMinutes(1)));
        String other = WORLD.newGame();
        IntStream.rangeClosed(1, 105).forEach(number -> stored(other, "newer " + number, Duration.ofSeconds(1)));

        assertThat(texts(TOKENS.user("ann")))
                .isEqualTo(IntStream.rangeClosed(6, 105).mapToObj(number -> "message " + number).toList());
    }

    @Test
    void eachGameHasARoomOfItsOwn() throws Exception {
        String ann = TOKENS.user("ann");
        String other = WORLD.newGame();
        try (ChatListener listener = new ChatListener()) {
            JsonNode here = answer(post(ann, "here"));
            JsonNode there = answer(send("POST", messages(other), ann, "{\"text\":\"there\"}"));
            String elsewhere = messages(other) + "/" + here.path("id").asLong();

            assertThat(send("PUT", elsewhere, ann, "{\"text\":\"moved\"}").statusCode()).isEqualTo(404);
            assertThat(send("DELETE", elsewhere, ann, null).statusCode()).isEqualTo(404);
            assertThat(send("GET", elsewhere + "/history", ann, null).statusCode()).isEqualTo(404);
            assertThat(send("DELETE", elsewhere, TOKENS.user("bob"), null).statusCode())
                    .as("not there, before it is somebody else's").isEqualTo(404);
            assertThat(history(ann).path("messages").valueStream()).containsExactly(here);
            assertThat(json.readTree(send("GET", messages(other), ann, null).body()).path("messages").valueStream())
                    .containsExactly(there);
            assertThat(listener.await(2)).map(json::readTree)
                    .containsExactly(frame(here), frame(other, there));
        }
    }

    @Test
    void theLimitIsAUsersOverAllGames() throws Exception {
        String ann = TOKENS.user("ann");
        String other = WORLD.newGame();
        for (int i = 0; i < 3; i++) {
            assertThat(post(ann, "here").statusCode()).isEqualTo(201);
        }
        for (int i = 0; i < 2; i++) {
            assertThat(send("POST", messages(other), ann, "{\"text\":\"there\"}").statusCode()).isEqualTo(201);
        }

        assertThat(post(ann, "sixth").statusCode()).isEqualTo(429);
        assertThat(send("POST", messages(other), ann, "{\"text\":\"sixth\"}").statusCode()).isEqualTo(429);
    }

    @Test
    void aGameThatWorldDoesNotShowIsNotFound() throws Exception {
        String ann = TOKENS.user("ann");
        String malformed = "game:not-a-uuid";
        String area = "area:00000000-0000-4000-8000-000000000001";
        for (String game : List.of(StubWorld.unknownGame(), malformed, area)) {
            assertEveryRoute(ann, game, 404);
        }
        assertThat(WORLD.callsFor(malformed) + WORLD.callsFor(area)).as("no game's id: world isn't asked").isZero();
        assertThat(jdbc.sql("SELECT count(*) FROM chat.messages").query(Long.class).single()).isZero();
    }

    @Test
    void withoutAnAnswerFromWorldItIsUnavailableUntilThereIsOne() throws Exception {
        String ann = TOKENS.user("ann");
        String game = StubWorld.unknownGame();
        for (int status : new int[] {500, 503, 401}) {
            WORLD.answer(game, status);
            assertEveryRoute(ann, game, 503);
        }
        WORLD.answer(game, 0);
        assertThat(send("GET", messages(game), ann, null).statusCode()).as("too slow").isEqualTo(503);
        WORLD.answer(game, 200);

        assertThat(send("GET", messages(game), ann, null).statusCode()).isEqualTo(200);
    }

    @Test
    void worldIsAskedWithTheCallersTokenAndAGameOnceFoundIsRemembered() throws Exception {
        String ann = TOKENS.user("ann");
        String game = WORLD.newGame();

        send("GET", messages(game), ann, null);
        send("GET", messages(game), TOKENS.user("bob"), null);

        assertThat(WORLD.calls).filteredOn(call -> call.id().equals(game))
                .containsExactly(new StubWorld.Call(game, "Bearer " + ann));
    }

    private void assertEveryRoute(String token, String game, int status) throws Exception {
        long id = stored("stays", Duration.ZERO);
        String one = messages(game) + "/" + id;
        for (String[] request : new String[][] {{"GET", messages(game), null},
                {"POST", messages(game), "{\"text\":\"x\"}"}, {"PUT", one, "{\"text\":\"x\"}"},
                {"DELETE", one, null}, {"GET", one + "/history", null}}) {
            assertThat(send(request[0], request[1], token, request[2]).statusCode())
                    .as(request[0] + " " + request[1]).isEqualTo(status);
        }
        jdbc.sql("DELETE FROM chat.messages").update();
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
    void theSixthPostOrEditInTenSecondsWaitsForTheFirstToAge() throws Exception {
        String token = TOKENS.user("ann");
        long id = answer(post(token, "message 0")).path("id").asLong();
        post(token, "message 1");
        post(token, "message 2");
        edit(token, id, "edit 1");
        assertThat(edit(token, id, "edit 2").statusCode()).isEqualTo(200);
        jdbc.sql("UPDATE chat.revisions SET written_at = written_at - interval '7 seconds' WHERE text = 'message 0'")
                .update();

        HttpResponse<String> refused = post(token, "too many");

        assertThat(refused.statusCode()).isEqualTo(429);
        assertThat(refused.headers().firstValue("Retry-After")).hasValue("3");
        assertThat(edit(token, id, "edit 3").statusCode()).isEqualTo(429);
        assertThat(edit(token, id, "edit 2").statusCode()).as("the same text writes nothing").isEqualTo(200);
        assertThat(post(TOKENS.user("bob"), "not limited").statusCode()).isEqualTo(201);
        assertThat(delete(token, id).statusCode()).as("deletes aren't limited").isEqualTo(200);
        jdbc.sql("UPDATE chat.revisions SET written_at = written_at - interval '3 seconds'").update();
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
        String one = MESSAGES + "/" + id;
        for (String[] request : new String[][] {{"GET", MESSAGES, null}, {"POST", MESSAGES, "{\"text\":\"x\"}"},
                {"PUT", one, "{\"text\":\"x\"}"}, {"DELETE", one, null}, {"GET", one + "/history", null}}) {
            assertThat(send(request[0], request[1], null, request[2]).statusCode()).isEqualTo(401);
            assertThat(send(request[0], request[1], TOKENS.from("someone-else"), request[2]).statusCode())
                    .isEqualTo(401);
            assertThat(send(request[0], request[1], TOKENS.service("someone"), request[2]).statusCode()).isEqualTo(403);
        }
        assertThat(texts(TOKENS.user("ann"))).containsExactly("stays");
    }

    @Test
    void anEditKeepsTheMessagesPlaceAndRaisesItsRevision() throws Exception {
        String ann = TOKENS.user("ann");
        JsonNode sent = answer(post(ann, "frist"));
        post(ann, "second");

        HttpResponse<String> edited = edit(ann, sent.path("id").asLong(), " first ");

        assertThat(sent.path("revision").asInt()).isEqualTo(1);
        assertThat(sent.has("editedAt")).isFalse();
        assertThat(edited.statusCode()).isEqualTo(200);
        assertThat(answer(edited).path("revision").asInt()).isEqualTo(2);
        assertThat(answer(edited).path("sentAt")).isEqualTo(sent.path("sentAt"));
        assertThat(answer(edited).has("editedAt")).isTrue();
        assertThat(history(ann).path("messages").get(0)).isEqualTo(answer(edited));
        assertThat(texts(ann)).containsExactly("first", "second");
        assertThat(edit(ann, sent.path("id").asLong(), "bad\u0000").statusCode()).isEqualTo(400);
    }

    @Test
    void anotherUserMayNeitherEditNorDelete() throws Exception {
        String ann = TOKENS.user("ann");
        long id = answer(post(ann, "mine")).path("id").asLong();
        // The same name is not the same user: ownership goes by the token's sub.
        String other = TOKENS.user("ann");

        assertThat(edit(other, id, "yours").statusCode()).isEqualTo(403);
        assertThat(delete(other, id).statusCode()).isEqualTo(403);
        assertThat(texts(ann)).containsExactly("mine");
    }

    @Test
    void aDeletedMessageKeepsItsPlaceWithoutTextAndStaysDeleted() throws Exception {
        String ann = TOKENS.user("ann");
        long id = answer(post(ann, "regret")).path("id").asLong();

        JsonNode deleted = answer(delete(ann, id));
        HttpResponse<String> again = delete(ann, id);

        assertThat(deleted.path("revision").asInt()).isEqualTo(2);
        assertThat(deleted.has("deletedAt")).isTrue();
        assertThat(deleted.has("text")).isFalse();
        assertThat(again.statusCode()).isEqualTo(200);
        assertThat(answer(again)).isEqualTo(deleted);
        assertThat(edit(ann, id, "regret").statusCode()).isEqualTo(409);
        assertThat(history(ann).path("messages").valueStream()).containsExactly(deleted);
    }

    @Test
    void anyUserReadsEveryTextAMessageHasHad() throws Exception {
        String ann = TOKENS.user("ann");
        String bob = TOKENS.user("bob");
        long id = answer(post(ann, "one")).path("id").asLong();
        edit(ann, id, "two");
        edit(ann, id, "one");

        JsonNode before = answer(historyOf(bob, id));
        delete(ann, id);
        JsonNode after = answer(historyOf(bob, id));

        assertThat(before.path("revisions").valueStream().map(revision -> revision.path("text").asString()))
                .containsExactly("one", "two", "one");
        assertThat(before.path("revisions").valueStream().map(revision -> revision.path("revision").asInt()))
                .containsExactly(1, 2, 3);
        assertThat(before.path("revisions").valueStream().map(revision ->
                        Instant.parse(revision.path("writtenAt").asString())))
                .isSorted();
        assertThat(before.has("deletedAt")).isFalse();
        assertThat(after.path("revisions")).isEqualTo(before.path("revisions"));
        assertThat(after.has("deletedAt")).isTrue();
    }

    @Test
    void editsAtOnceWithADeletionEachGetARevisionOfTheirOwn() throws Exception {
        String ann = TOKENS.user("ann");
        long id = answer(post(ann, "start")).path("id").asLong();
        List<Callable<Integer>> changes = new ArrayList<>();
        changes.add(() -> delete(ann, id).statusCode());
        for (int i = 0; i < 4; i++) {
            String text = "edit " + i;
            changes.add(() -> edit(ann, id, text).statusCode());
        }
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (Future<Integer> status : executor.invokeAll(changes)) {
                assertThat(status.get()).isIn(200, 409);
            }
        }

        int revisionsWritten = answer(historyOf(ann, id)).path("revisions").size();
        // The revisions of the text and one for the deletion, which nothing follows.
        assertThat(history(ann).path("messages").get(0).path("revision").asInt()).isEqualTo(revisionsWritten + 1);
    }

    @Test
    void messagesOlderThanThirtyDaysAreNeitherServedNorKept() throws Exception {
        String ann = TOKENS.user("ann");
        long expired = stored("expired", Duration.ofDays(30).plusMinutes(1));
        stored("kept", Duration.ofDays(30).minusMinutes(1));

        assertThat(texts(ann)).containsExactly("kept");
        assertThat(historyOf(ann, expired).statusCode()).isEqualTo(404);
        assertThat(edit(ann, expired, "new").statusCode()).isEqualTo(404);
        assertThat(delete(ann, expired).statusCode()).isEqualTo(404);
        chatRoom.deleteExpired();
        assertThat(jdbc.sql("SELECT text FROM chat.revisions").query(String.class).list()).containsExactly("kept");
        assertThat(jdbc.sql("SELECT count(*) FROM chat.messages").query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void eachChangeGoesOutAsTheMessageThatItLeft() throws Exception {
        String ann = TOKENS.user("ann");
        try (ChatListener listener = new ChatListener()) {
            JsonNode sent = answer(post(ann, "hello"));
            long id = sent.path("id").asLong();
            JsonNode edited = answer(edit(ann, id, "hello all"));
            edit(ann, id, "hello all");
            JsonNode deleted = answer(delete(ann, id));
            delete(ann, id);
            JsonNode last = answer(post(ann, "bye"));

            assertThat(listener.await(4)).map(json::readTree)
                    .containsExactly(frame(sent), frame(edited), frame(deleted), frame(last));
        }
    }

    private ObjectNode frame(JsonNode message) {
        return frame(GAME, message);
    }

    private ObjectNode frame(String game, JsonNode message) {
        ObjectNode frame = json.createObjectNode().put("type", "chat").put("game", game);
        frame.set("message", message);
        return frame;
    }

    @Test
    void theLongestMessagesFitInANotification() throws Exception {
        try (ChatListener listener = new ChatListener()) {
            // Four bytes of UTF-8 each; the two that JSON escapes take two.
            for (String text : List.of(EMOJI.repeat(500), "\"\\".repeat(250))) {
                String token = TOKENS.user("u".repeat(64));
                long id = answer(post(token, "short")).path("id").asLong();
                // Edited, the frame is at its longest.
                assertThat(edit(token, id, text).statusCode()).isEqualTo(200);
                assertThat(json.readTree(listener.await(2).getLast()).path("message").path("text").asString())
                        .isEqualTo(text);
            }
        }
    }

    @Test
    void aPostThatRollsBackIsNeitherStoredNorAnnounced() throws Exception {
        try (ChatListener listener = new ChatListener()) {
            transactions.executeWithoutResult(status -> {
                chatRoom.post(GAME, new Sender("someone", "someone"), MessageText.of("never"));
                status.setRollbackOnly();
            });
            post(TOKENS.user("ann"), "committed");

            assertThat(listener.await(1)).singleElement().asString().contains("committed");
            assertThat(texts(TOKENS.user("ann"))).containsExactly("committed");
        }
    }
}
