package com.pessimisticit.scarcity.world.games;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.TestSupport;
import com.pessimisticit.scarcity.world.WorldTest;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.Stash;
import com.pessimisticit.scarcity.world.seed.WorldIds;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** {@code POST /api/world/games} and {@code GET /api/world/games/profiles} (#455). */
class GameApiTest extends WorldTest {

    @Test
    void theProfilesListTheDescentWithWhatACharacterMayBe() throws Exception {
        HttpResponse<String> response = get(port, "/api/world/games/profiles", TestSupport.validToken());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        JsonNode descent = json(response).path("profiles").path(0);
        assertThat(descent.path("name").asText()).isEqualTo("descent");
        JsonNode character = descent.path("options").path("character");
        assertThat(character.path("races").path(0).asText()).isEqualTo("human");
        assertThat(character.path("characterClasses").path(0).asText()).isEqualTo("fighter");
        assertThat(character.path("backgrounds").path(0).asText()).isEqualTo("adventurer");
        assertThat(character.path("defaultChoice").path("race").asText()).isEqualTo("human");
        assertThat(character.path("defaultChoice").has("name")).as("the username is the default").isFalse();
        assertThat(character.path("maxNameLength").asInt()).isEqualTo(32);
    }

    /**
     * The area's turn queue, the active entity first. Everyone in a new game is idle since 0, so the queue takes them
     * in id order (docs/actions.md, "Turns"), and the ids are new: the npc the game is about is not always first.
     */
    private static List<String> queued(Area area) {
        return Stream.concat(Stream.of(area.activeEntity()), area.pending().stream())
                .map(turn -> turn.entity()).toList();
    }

    @Test
    void theProfilesListTheDiveWithNoOptions() throws Exception {
        JsonNode profiles = json(get(port, "/api/world/games/profiles", TestSupport.validToken())).path("profiles");
        assertThat(StreamSupport.stream(profiles.spliterator(), false).map(profile -> profile.path("name").asText()))
                .containsExactly("descent", "dive");
        assertThat(profiles.path(1).path("options").isObject()).isTrue();
        assertThat(profiles.path(1).path("options").isEmpty()).isTrue();
    }

    @Test
    void aDiveIsMadeForItsOwnerWithTheDiverUp() throws Exception {
        HttpResponse<String> response = postGame("{\"profile\":\"dive\",\"options\":{}}", TestSupport.userToken(SUB));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        JsonNode made = json(response);
        String gameId = made.path("game").asText();
        String areaId = made.path("area").asText();
        assertThat(gameId).isNotEqualTo(WorldIds.DIVE_GAME);

        Game game = (Game) resource(gameId);
        assertThat(game.ownedBy(SUB)).isTrue();
        assertThat(game.seed()).isNotNull();
        Area area = (Area) resource(areaId);
        assertThat(area.depth()).isZero();
        assertThat(queued(area)).contains(made.path("entity").asText());
        Entity diver = entity(made.path("entity").asText());
        assertThat(diver.prototype()).isEqualTo("diver");
        assertThat(diver.controller()).isEqualTo(new Controller.Service("diver"));
        assertThat(resource(areaId).children()).anyMatch(id -> id.startsWith("cell:"));

        JsonNode first = json(get(port, "/api/world/log?area=" + areaId, TestSupport.validToken()))
                .path("entries").path(0);
        assertThat(first.path("kind").asText()).isEqualTo("snapshot");
        assertThat(first.has("generation")).isTrue();
    }

    @Test
    void aDiveTakesNoOptions() throws Exception {
        for (String options : List.of("{\"depth\":3}", "[]")) {
            HttpResponse<String> response = postGame("{\"profile\":\"dive\",\"options\":" + options + "}",
                    TestSupport.userToken(SUB));
            assertThat(response.statusCode()).as(response.body()).isEqualTo(400);
            assertThat(json(response).path("error").asText()).contains("options");
        }
    }

    @Test
    void aPlayerPicksUpGearAndWearsIt() throws Exception {
        JsonNode made = json(postGame(DESCENT, TestSupport.userToken(SUB)));
        String player = made.path("entity").asText();
        withoutMobs(made.path("area").asText());
        List<String> kit = resource(player).children();
        String stash = "entity:00000000-0000-4000-8000-0000000000e2";
        String ring = "item:00000000-0000-4000-8000-0000000000e3";
        Item item = new ItemTemplate("copper-ring").of(5.0).withId(ring);
        tx.executeWithoutResult(_ -> {
            store.create(Stash.at(entity(player).position()).holding(Map.of(ring, item)).withId(stash),
                    made.path("area").asText());
            store.create(item, stash);
        });
        assertThat(act(player, "pick-up", "{\"item\":\"" + ring + "\"}").statusCode()).isEqualTo(200);

        List<String> picked = resource(player).children().stream().filter(id -> !kit.contains(id)).toList();
        assertThat(picked).hasSize(1).doesNotContain(ring);
        assertThat(store.exists(stash)).as("left empty").isFalse();
        assertThat(act(player, "equip", "{\"item\":\"" + picked.getFirst() + "\"}").statusCode()).isEqualTo(200);
        Item worn = (Item) resource(picked.getFirst());
        assertThat(worn.prototype()).isEqualTo("copper-ring");
        assertThat(worn.equipped()).isTrue();
    }

    private HttpResponse<String> act(String entity, String type, String params) throws Exception {
        return postIntent("{\"entity\":\"" + entity + "\",\"actionSpec\":{\"type\":\"" + type + "\",\"params\":"
                + params + "}}", TestSupport.userToken(SUB));
    }

    @Test
    void badOptionsAreA400AndWriteNothing() throws Exception {
        long before = jdbc.queryForObject("SELECT count(*) FROM resources", Long.class);
        for (String body : List.of(
                "{\"profile\":\"descent\",\"options\":{\"character\":{\"race\":\"elf\",\"characterClass\":\"fighter\","
                        + "\"background\":\"adventurer\"}}}",
                "{\"profile\":\"descent\",\"options\":{\"depth\":3}}",
                "{\"profile\":\"dungeon\",\"options\":{}}",
                "{\"profile\":\"descent\"}",
                "{\"profile\":\"descent\",\"options\":{},\"extra\":1}",
                "not json")) {
            HttpResponse<String> response = postGame(body, TestSupport.userToken(SUB));
            assertThat(response.statusCode()).as(body + " -> " + response.body()).isEqualTo(400);
            assertThat(json(response).path("error").asText()).as(body).isNotBlank();
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM resources", Long.class)).isEqualTo(before);
    }

    @Test
    void anonymousIsA401AndAServiceA403() throws Exception {
        assertThat(postGame(DESCENT, null).statusCode()).isEqualTo(401);
        assertThat(get(port, "/api/world/games/profiles", null).statusCode()).isEqualTo(401);
        assertThat(postGame(DESCENT, SERVICE).statusCode()).isEqualTo(403);
    }

    @Test
    void aDescentIsMadeWithTheUsersCharacterOnTheStairs() throws Exception {
        HttpResponse<String> response = postGame(
                "{\"profile\":\"descent\",\"options\":{\"character\":{\"race\":\"human\","
                + "\"characterClass\":\"fighter\",\"background\":\"adventurer\"}}}", TestSupport.userToken(SUB));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        JsonNode made = json(response);
        String areaId = made.path("area").asText();
        assertThat(response.headers().firstValue("Location"))
                .hasValue("/api/world/resources/" + made.path("game").asText());
        Player player = (Player) entity(made.path("entity").asText());
        assertThat(player.controller()).isEqualTo(new Controller.User(SUB));
        assertThat(player.prototype()).isEqualTo("human");
        assertThat(player.characterClass()).isEqualTo("fighter");
        assertThat(player.wearing()).as("the adventurer's kit, worn").hasSize(5);
        assertThat(resource(player.id()).children()).as("and a potion").hasSize(6)
                .filteredOn(id -> ((Item) resource(id)).equipped()).hasSize(5);
        assertThat(queued((Area) resource(areaId))).contains(player.id());
        JsonNode first = json(get(port, "/api/world/log?area=" + areaId, TestSupport.validToken()))
                .path("entries").path(0);
        assertThat(first.path("kind").asText()).isEqualTo("snapshot");
        assertThat(first.path("generation").has("tessellation")).isTrue();
        assertThat(first.path("draws").isEmpty()).as("no generation draw is logged").isTrue();
        assertThat(((Area) resource(made.path("area").asText())).depth()).isZero();
        assertThat(((Game) resource(made.path("game").asText())).result()).isNull();
        assertThat(children(made.path("area").asText())).as("stairs down to take")
                .anyMatch(entity -> "stairs-down".equals(entity.prototype()));
        assertThat(children(made.path("area").asText())).filteredOn(Stash.class::isInstance).as("a find on its floor")
                .singleElement().satisfies(stash -> assertThat(stash.children()).hasSize(1));
    }

    private static String descentNamed(String nameJson) {
        return "{\"profile\":\"descent\",\"options\":{\"character\":{\"race\":\"human\",\"characterClass\":\"fighter\","
                + "\"background\":\"adventurer\",\"name\":" + nameJson + "}}}";
    }

    @Test
    void aCharacterHasTheNameItsUserChose() throws Exception {
        HttpResponse<String> response = postGame(descentNamed("\"Zo\u00eb the Bold\""), TestSupport.userToken(SUB));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        assertThat(((Player) entity(json(response).path("entity").asText())).name()).isEqualTo("Zo\u00eb the Bold");
    }

    @Test
    void aBadCharacterNameIsA400ThatSaysWhy() throws Exception {
        for (String name : List.of("\"\"", "\" Bob\"", "\"<b>\"", "\"" + "x".repeat(33) + "\"")) {
            HttpResponse<String> response = postGame(descentNamed(name), TestSupport.userToken(SUB));
            assertThat(response.statusCode()).as(name + " -> " + response.body()).isEqualTo(400);
            assertThat(json(response).path("error").asText()).as(name).contains("name: m");
        }
    }
}
