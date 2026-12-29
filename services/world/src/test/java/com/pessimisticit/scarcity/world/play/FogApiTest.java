package com.pessimisticit.scarcity.world.play;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.pessimisticit.scarcity.resourcemodel.ChangeBatch;
import com.pessimisticit.scarcity.resourcemodel.ChangeBatch.Change;
import com.pessimisticit.scarcity.world.TestSupport;
import com.pessimisticit.scarcity.world.WorldTest;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.seed.WorldIds;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * What clients read and are sent of an area with a user's character in it (docs/resources.md, "What a player sees").
 */
class FogApiTest extends WorldTest {

    private static final String SPECTATOR = TestSupport.userToken("00000000-0000-4000-8000-0000000000bb");
    private static final String GOBLIN = "entity:00000000-0000-4000-8000-0000000000d2";
    private static final String DESCENT = "{\"profile\":\"descent\",\"options\":{\"character\":{\"race\":\"human\","
            + "\"characterClass\":\"fighter\",\"background\":\"adventurer\"}}}";

    private JsonNode read(String path, String token) throws Exception {
        HttpResponse<String> response = get(port, "/api/world/" + path, token);
        assertThat(response.statusCode()).as(path + " " + response.body()).isEqualTo(200);
        return json(response);
    }

    private JsonNode read(String path) throws Exception {
        return read(path, TestSupport.userToken(SUB));
    }

    /** Everything a client loads of an area, by id, as it does it: the area, its children, then what those hold. */
    private Map<String, JsonNode> load(String areaId) throws Exception {
        Map<String, JsonNode> held = new HashMap<>();
        held.put(areaId, read("resources/" + areaId));
        List<String> parents = List.of(areaId);
        for (int depth = 0; depth < 2; depth++) {
            Map<String, JsonNode> found = new HashMap<>();
            for (String parent : parents) {
                int page = 0;
                JsonNode body;
                do {
                    body = read("resources/" + parent + "/children?size=200&page=" + page++);
                    body.path("items").forEach(item -> found.put(item.path("id").asString(), item));
                } while (page * 200 < body.path("total").asInt());
            }
            held.putAll(found);
            parents = found.values().stream().filter(item -> !item.path("children").isEmpty())
                    .map(item -> item.path("id").asString()).toList();
        }
        return held;
    }

    private Map<String, Long> versions(String areaId) throws Exception {
        Map<String, Long> versions = new TreeMap<>();
        read("resources/" + areaId + "/versions").path("versions").properties()
                .forEach(entry -> versions.put(entry.getKey(), entry.getValue().asLong()));
        return versions;
    }

    private static Map<String, Long> versionsOf(Map<String, JsonNode> held) {
        return held.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().path("version").asLong()));
    }

    private void act(String entity, String action, String params, String token) throws Exception {
        HttpResponse<String> response = postIntent("{\"entity\":\"" + entity + "\",\"actionSpec\":{\"type\":\"" + action
                + "\",\"params\":" + params + "}}", token);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    }

    @Test
    void aNewDescentShowsOnlyWhatItsCharacterSeesToWhoeverLooks() throws Exception {
        JsonNode made = json(postGame(DESCENT, TestSupport.userToken(SUB)));
        String areaId = made.path("area").asString();
        String player = made.path("entity").asString();

        Map<String, JsonNode> held = load(areaId);
        assertThat(held).containsKey(player);
        assertThat(held).as("the character's gear too")
                .containsKeys(resource(player).children().toArray(String[]::new));
        assertThat(held.get(areaId).path("floor").asString()).as("the view keeps the area's look").isNotEmpty();
        assertThat(versionsOf(held)).isEqualTo(versions(areaId));
        assertThat(held.keySet())
                .isSubsetOf(store.versions(areaId).keySet())
                .hasSizeLessThan(store.versions(areaId).size() / 2);
        List<String> hidden = children(areaId).stream().map(Entity::id).filter(id -> !held.containsKey(id)).toList();
        assertThat(hidden).isNotEmpty();

        assertThat(get(port, "/api/world/resources/" + hidden.getFirst(), TestSupport.userToken(SUB)).statusCode())
                .isEqualTo(404);
        assertThat(read("resources/by-id?id=" + hidden.getFirst() + "&id=" + player).path("items"))
                .extracting(item -> item.path("id").asString()).containsExactly(player);
        assertThat(get(port, "/api/world/where?from=" + areaId + "&entity=" + hidden.getFirst(),
                TestSupport.userToken(SUB)).statusCode()).as("nor told where it is").isEqualTo(404);
        assertThat(read("where?entity=" + player, SPECTATOR).path("area").asString()).isEqualTo(areaId);
        for (String path : List.of("resources?type=entity&size=200&game=" + made.path("game").asString(),
                "resources/" + areaId, "resources/" + areaId + "/versions", "log?area=" + areaId)) {
            String shown = read(path).toString();
            assertThat(hidden).as(path).noneMatch(shown::contains);
            assertThat(read(path, SPECTATOR).toString()).as("a spectator: " + path).isEqualTo(shown);
        }
        assertThat(read("log?area=" + areaId).path("entries").path(0).path("kind").asString()).isEqualTo("snapshot");
    }

    @Test
    void theBatchesTakeAClientFromOneViewToTheNext() throws Exception {
        insertHero();
        act(HERO, "wait", "{\"duration\":1.0}", TestSupport.userToken(SUB));
        Map<String, JsonNode> held = load(WorldIds.AREA);
        long logSeq = read("resources/" + WorldIds.AREA + "/versions").path("logSeq").asLong();
        BATCHES.clear();
        act(WorldIds.ORBITER, "step", "{\"to\":{\"x\":8.0,\"y\":5.0}}", ORBITAL);
        long deadline = System.currentTimeMillis() + 10_000;
        while (BATCHES.isEmpty() && System.currentTimeMillis() < deadline) {
            Thread.sleep(20);
        }
        ChangeBatch batch = BATCHES.element();
        assertThat(batch.fromLogSeq()).isEqualTo(logSeq);
        assertThat(batch.changes()).isNotEmpty();
        for (Change change : batch.changes()) {
            assertThat(change.kind()).isEqualTo(Change.Kind.UPDATE);
            assertThat(change.version()).isEqualTo(held.get(change.id()).path("version").asLong() + 1);
            held.put(change.id(), change.applyTo((ObjectNode) held.get(change.id())));
        }
        assertThat(versionsOf(held)).isEqualTo(versions(WorldIds.AREA));
        Map<String, JsonNode> now = load(WorldIds.AREA);
        batch.changes().forEach(change -> assertThat(WorldJson.MODEL.toJson(held.get(change.id())))
                .isEqualTo(WorldJson.MODEL.toJson(now.get(change.id()))));
    }

    /** Whoever is up acts, until the goblin has killed the hero. */
    private void fightToTheDeath() throws Exception {
        for (int turn = 0; turn < 200 && store.exists(HERO); turn++) {
            String up = area().activeEntity().entity();
            if (up.equals(GOBLIN)) {
                act(GOBLIN, "strike", "{\"target\":\"" + HERO + "\"}", TestSupport.serviceToken("brawler"));
            } else {
                act(up, "wait", "{\"duration\":5.0}", up.equals(HERO) ? TestSupport.userToken(SUB) : ORBITAL);
            }
        }
        assertThat(store.exists(HERO)).isFalse();
    }

    @Test
    void onceTheCharacterIsDeadTheWholeAreaIsShown() throws Exception {
        insertHero();
        Position farAway = new Position(500.0, 500.0);
        tx.executeWithoutResult(_ -> {
            ObjectNode state = (ObjectNode) WorldJson.MODEL.toTree(entity(HERO));
            state.put("hp", 0.01).put("maxHp", 1.0).put("damageable", true);
            store.update(WorldJson.MODEL.fromJson(state, Entity.class));
            store.create(Prototypes.standard().get("goblin").withPosition(new Position(2.7, 2.0)).withId(GOBLIN),
                    WorldIds.AREA);
            store.create(Prototypes.standard().get("pillar").withPosition(farAway)
                    .withId("entity:00000000-0000-4000-8000-0000000000d3"), WorldIds.AREA);
        });
        act(HERO, "wait", "{\"duration\":1.0}", TestSupport.userToken(SUB));
        assertThat(load(WorldIds.AREA))
                .containsKey(GOBLIN)
                .doesNotContainKey("entity:00000000-0000-4000-8000-0000000000d3");
        BATCHES.clear();

        fightToTheDeath();

        assertThat(read("log?area=" + WorldIds.AREA).path("entries"))
                .as("what came after its death, the character didn't perceive")
                .filteredOn(entry -> entry.has("perceived"))
                .extracting(entry -> entry.path("type").asString(), entry -> entry.path("perceived").asBoolean())
                .containsExactly(tuple("noise", false), tuple("attack", false));
        assertThat(versions(WorldIds.AREA)).isEqualTo(new TreeMap<>(store.versions(WorldIds.AREA)));
        long deadline = System.currentTimeMillis() + 10_000;
        while (BATCHES.stream().noneMatch(ChangeBatch::reloading) && System.currentTimeMillis() < deadline) {
            Thread.sleep(20);
        }
        assertThat(BATCHES).anyMatch(ChangeBatch::reloading);
    }
}
