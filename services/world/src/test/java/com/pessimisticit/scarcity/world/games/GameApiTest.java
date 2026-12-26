package com.pessimisticit.scarcity.world.games;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.TestSupport;
import com.pessimisticit.scarcity.world.WorldTest;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Stash;
import com.pessimisticit.scarcity.world.seed.ArenaGame;
import com.pessimisticit.scarcity.world.seed.ArenaRack;
import com.pessimisticit.scarcity.world.seed.TestArea;
import com.pessimisticit.scarcity.world.seed.WorldIds;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** {@code POST /api/world/games} and {@code GET /api/world/games/profiles} (#455). */
class GameApiTest extends WorldTest {

    @Test
    void theProfilesListTheArenaAndItsMobs() throws Exception {
        HttpResponse<String> response = get(port, "/api/world/games/profiles", TestSupport.validToken());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        JsonNode arena = json(response).path("profiles").path(0);
        assertThat(arena.path("name").asText()).isEqualTo("arena");
        assertThat(arena.path("options").path("maxDensPerMob").asInt()).isEqualTo(4);
        assertThat(StreamSupport.stream(arena.path("options").path("mobs").spliterator(), false)
                .map(mob -> mob.path("prototype").asText() + "/" + mob.path("faction").asText()))
                .startsWith("goblin/goblin", "wild-dog/beast", "cave-spider/swarm")
                .hasSize(ArenaGame.MOBS.size());
        JsonNode character = arena.path("options").path("character");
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
    void theProfilesListTheDiveAndTheOrbiterWithNoOptions() throws Exception {
        JsonNode profiles = json(get(port, "/api/world/games/profiles", TestSupport.validToken())).path("profiles");
        assertThat(StreamSupport.stream(profiles.spliterator(), false).map(profile -> profile.path("name").asText()))
                .containsExactly("arena", "descent", "dive", "orbiter");
        for (int i : new int[] {2, 3}) {
            assertThat(profiles.path(i).path("options").isObject()).isTrue();
            assertThat(profiles.path(i).path("options").isEmpty()).isTrue();
        }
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
    void anOrbiterGameIsACopyOfTheTestAreaForItsOwnerWithTheOrbiterUp() throws Exception {
        HttpResponse<String> response =
                postGame("{\"profile\":\"orbiter\",\"options\":{}}", TestSupport.userToken(SUB));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        JsonNode made = json(response);
        assertThat(((Game) resource(made.path("game").asText())).ownedBy(SUB)).isTrue();
        Area area = (Area) resource(made.path("area").asText());
        assertThat(area.id()).isNotEqualTo(WorldIds.AREA);
        assertThat(area.time()).isZero();
        Entity orbiter = entity(made.path("entity").asText());
        assertThat(queued(area)).contains(orbiter.id());
        assertThat(orbiter.prototype()).isEqualTo("orbiter");
        assertThat(orbiter.controller()).isEqualTo(new Controller.Service("orbital"));
        assertThat(area.children()).hasSize(2 + TestArea.MICE.size() + TestArea.standard().walls().size())
                .doesNotContain(WorldIds.ORBITER, WorldIds.PILLAR);
        assertThat(postGame("{\"profile\":\"orbiter\",\"options\":[]}", TestSupport.userToken(SUB)).statusCode())
                .isEqualTo(400);
    }

    @Test
    void aDiveTakesNoOptions() throws Exception {
        HttpResponse<String> response = postGame("{\"profile\":\"dive\",\"options\":{\"depth\":3}}",
                TestSupport.userToken(SUB));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(400);
        assertThat(json(response).path("error").asText()).contains("options");
    }

    @Test
    void anArenaIsMadeWithItsDensAndTheUsersCharacterUp() throws Exception {
        HttpResponse<String> response = postGame(ARENA, TestSupport.userToken(SUB));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        JsonNode made = json(response);
        String gameId = made.path("game").asText();
        String areaId = made.path("area").asText();
        String playerId = made.path("entity").asText();
        assertThat(response.headers().firstValue("Location")).hasValue("/api/world/resources/" + gameId);

        HttpResponse<String> game = get(port, "/api/world/resources/" + gameId, TestSupport.validToken());
        assertThat(game.statusCode()).isEqualTo(200);
        assertThat(json(game).path("children").path(0).asText()).isEqualTo(areaId);
        assertThat(((Game) resource(gameId)).factions().byName()).containsOnlyKeys("goblin", "beast");

        List<Entity> children = children(areaId);
        assertThat(children).filteredOn(entity -> "den".equals(entity.prototype())).hasSize(3);
        assertThat(resource(areaId).children()).anyMatch(id -> id.startsWith("cell:"));
        Player player = (Player) entity(playerId);
        assertThat(player.controller()).isEqualTo(new Controller.User(SUB));
        assertThat(player.prototype()).isEqualTo("human");
        assertThat(player.characterClass()).isEqualTo("fighter");
        assertThat(player.wearing()).as("the adventurer's kit, worn").hasSize(5);
        assertThat(resource(playerId).children()).as("and a potion").hasSize(6)
                .filteredOn(id -> ((Item) resource(id)).equipped()).hasSize(5);
        assertThat(((Area) resource(areaId)).activeEntity().entity())
                .isEqualTo(playerId);

        JsonNode log = json(get(port, "/api/world/log?area=" + areaId, TestSupport.validToken()));
        JsonNode first = log.path("entries").path(0);
        assertThat(first.path("kind").asText()).isEqualTo("snapshot");
        assertThat(first.path("generation").path("profile").asText()).isEqualTo("arena");
        assertThat(first.path("generation").path("options").path("character").path("race").asText()).isEqualTo("human");
        assertThat(first.path("generation").path("tessellation").path("type").asText()).isEqualTo("hexagons");
        assertThat(first.path("draws").isEmpty()).as("no generation draw is logged").isTrue();
    }

    @Test
    void whenThePlayerWaitsTheDensSpawn() throws Exception {
        JsonNode made = json(postGame(ARENA, TestSupport.userToken(SUB)));
        String areaId = made.path("area").asText();
        HttpResponse<String> response =
                postIntent(waitIntent(made.path("entity").asText(), 60.0), TestSupport.userToken(SUB));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        List<String> dens = children(areaId).stream()
                .filter(entity -> "den".equals(entity.prototype()))
                .map(Entity::id)
                .toList();
        List<Entity> mobs = children(areaId).stream().filter(entity -> entity.spawner() != null).toList();
        assertThat(mobs).isNotEmpty().allSatisfy(mob -> {
            assertThat(dens).contains(mob.spawner());
            assertThat(mob.prototype()).isIn(ArenaGame.MOBS);
        });
    }

    @Test
    void thePlayerPicksUpGearFromTheRackAndWearsIt() throws Exception {
        JsonNode made = json(postGame(ARENA, TestSupport.userToken(SUB)));
        String areaId = made.path("area").asText();
        String player = made.path("entity").asText();
        List<String> kit = resource(player).children();
        Entity rack = children(areaId).stream().filter(Stash.class::isInstance).findFirst().orElseThrow();
        String ring = resource(rack.id()).children().stream()
                .filter(id -> "copper-ring".equals(((Item) resource(id)).prototype())).findFirst().orElseThrow();

        assertThat(act(player, "pick-up", "{\"item\":\"" + ring + "\"}").statusCode())
                .as("the rack is 1.5 m away, out of reach").isEqualTo(422);
        Position near = new Position(ArenaRack.SPOT.x() - 0.5, ArenaRack.SPOT.y());
        assertThat(act(player, "step", "{\"to\":{\"x\":" + near.x() + ",\"y\":" + near.y() + "}}").statusCode())
                .isEqualTo(200);
        assertThat(act(player, "pick-up", "{\"item\":\"" + ring + "\"}").statusCode()).isEqualTo(200);

        List<String> picked = resource(player).children().stream().filter(id -> !kit.contains(id)).toList();
        assertThat(picked).hasSize(1).doesNotContain(ring);
        assertThat(resource(rack.id()).children()).hasSize(ArenaRack.ITEMS.size() - 1).doesNotContain(ring);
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
                "{\"profile\":\"arena\",\"options\":{\"dens\":[]}}",
                "{\"profile\":\"arena\",\"options\":{\"dens\":[{\"prototype\":\"pillar\",\"count\":1}]}}",
                "{\"profile\":\"arena\",\"options\":{\"dens\":[{\"prototype\":\"goblin\",\"count\":5}]}}",
                "{\"profile\":\"arena\",\"options\":{}}",
                "{\"profile\":\"arena\",\"options\":{\"dens\":[{\"prototype\":\"goblin\",\"count\":1}],"
                        + "\"character\":{\"race\":\"elf\",\"characterClass\":\"fighter\","
                        + "\"background\":\"adventurer\"}}}",
                "{\"profile\":\"dungeon\",\"options\":{}}",
                "{\"profile\":\"arena\"}",
                "{\"profile\":\"arena\",\"options\":{\"dens\":[]},\"extra\":1}",
                "not json")) {
            HttpResponse<String> response = postGame(body, TestSupport.userToken(SUB));
            assertThat(response.statusCode()).as(body + " -> " + response.body()).isEqualTo(400);
            assertThat(json(response).path("error").asText()).as(body).isNotBlank();
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM resources", Long.class)).isEqualTo(before);
    }

    @Test
    void anonymousIsA401AndAServiceA403() throws Exception {
        assertThat(postGame(ARENA, null).statusCode()).isEqualTo(401);
        assertThat(get(port, "/api/world/games/profiles", null).statusCode()).isEqualTo(401);
        assertThat(postGame(ARENA, ORBITAL).statusCode()).isEqualTo(403);
    }

    @Test
    void aDescentIsMadeWithTheUsersCharacterOnTheStairs() throws Exception {
        JsonNode profile =
                json(get(port, "/api/world/games/profiles", TestSupport.validToken())).path("profiles").path(1);
        assertThat(profile.path("options").path("character").path("defaultChoice").path("race").asText())
                .isEqualTo("human");

        HttpResponse<String> response = postGame(
                "{\"profile\":\"descent\",\"options\":{\"character\":{\"race\":\"human\","
                + "\"characterClass\":\"fighter\",\"background\":\"adventurer\"}}}", TestSupport.userToken(SUB));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        JsonNode made = json(response);
        Player player = (Player) entity(made.path("entity").asText());
        assertThat(player.controller()).isEqualTo(new Controller.User(SUB));
        assertThat(resource(player.id()).children()).as("the adventurer's kit").hasSize(6);
        assertThat(((Area) resource(made.path("area").asText())).depth()).isZero();
        assertThat(((Game) resource(made.path("game").asText())).result()).isNull();
        assertThat(children(made.path("area").asText())).as("stairs down to take")
                .anyMatch(entity -> "stairs-down".equals(entity.prototype()));
        assertThat(children(made.path("area").asText())).filteredOn(Stash.class::isInstance).as("a find on its floor")
                .singleElement().satisfies(stash -> assertThat(stash.children()).hasSize(1));

        assertThat(postGame("{\"profile\":\"descent\",\"options\":{\"character\":{\"race\":\"elf\","
                + "\"characterClass\":\"fighter\",\"background\":\"adventurer\"}}}", TestSupport.userToken(SUB))
                .statusCode())
                .isEqualTo(400);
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
