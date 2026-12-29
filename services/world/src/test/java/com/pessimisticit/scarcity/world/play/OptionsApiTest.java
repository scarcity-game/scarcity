package com.pessimisticit.scarcity.world.play;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.TestSupport;
import com.pessimisticit.scarcity.world.WorldTest;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Stash;
import com.pessimisticit.scarcity.world.seed.WorldIds;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** {@code GET /api/world/options} (docs/actions.md, "Options"). The test room's pillar stands at (5, 4). */
class OptionsApiTest extends WorldTest {

    private static final String MINE = "entity:00000000-0000-4000-8000-0000000000e0";
    private static final String NEAR = "entity:00000000-0000-4000-8000-0000000000e1";
    private static final String BEHIND = "entity:00000000-0000-4000-8000-0000000000e2";
    private static final String STASH = "entity:00000000-0000-4000-8000-0000000000e3";
    private static final String FAR_STASH = "entity:00000000-0000-4000-8000-0000000000e4";
    private static final String DAGGER = "item:00000000-0000-4000-8000-0000000000e5";
    private static final String CAP = "item:00000000-0000-4000-8000-0000000000e6";
    private static final String SWORD = "item:00000000-0000-4000-8000-0000000000e7";
    private static final String FAR_SWORD = "item:00000000-0000-4000-8000-0000000000e8";

    @BeforeEach
    void aGoblinTheUserPlaysAmongOthers() {
        insertGoblin(MINE, new Position(3.0, 4.0), new Controller.User(SUB));
        insertGoblin(NEAR, new Position(3.7, 4.0), null);
        insertGoblin(BEHIND, new Position(7.0, 4.0), null);
        insertItem("dagger", DAGGER, MINE);
        insertItem("leather-cap", CAP, MINE);
        insertStash(STASH, new Position(3.0, 4.5), SWORD);
        insertStash(FAR_STASH, new Position(3.0, 6.5), FAR_SWORD);
    }

    private void insertGoblin(String id, Position position, Controller controller) {
        Entity goblin = Prototypes.standard().get("goblin").withPosition(position).withController(controller)
                .withActions(List.of("step", "wait", "strike", "throw", "pick-up", "equip", "unequip",
                        "drop")).withId(id);
        tx.executeWithoutResult(_ -> store.create(goblin, WorldIds.AREA));
    }

    private void insertItem(String prototype, String id, String holder) {
        Item item = ItemPrototypes.standard().get(prototype).withId(id);
        tx.executeWithoutResult(_ -> store.create(item, holder));
    }

    private void insertStash(String id, Position position, String item) {
        Item sword = ItemPrototypes.standard().get("longsword").withId(item);
        tx.executeWithoutResult(_ -> store.create(Stash.at(position).holding(Map.of(item, sword)).withId(id),
                WorldIds.AREA));
        insertItem("longsword", item, id);
    }

    private HttpResponse<String> options(String entity, String token) throws Exception {
        return get(port, "/api/world/options?entity=" + entity, token);
    }

    private List<JsonNode> optionsOf(String type) throws Exception {
        return optionsOf(MINE, type);
    }

    private List<JsonNode> optionsOf(String entity, String type) throws Exception {
        HttpResponse<String> response = options(entity, TestSupport.validToken());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return StreamSupport.stream(json(response).path("options").spliterator(), false)
                .filter(option -> option.path("type").asString().equals(type)).toList();
    }

    private JsonNode only(String type, String param, String id) throws Exception {
        return optionsOf(type).stream().filter(option -> option.path("params").path(param).asString().equals(id))
                .findFirst().orElseThrow();
    }

    @Test
    void aBlowSaysWhomItReachesAndHowFarTheOthersAre() throws Exception {
        JsonNode near = only("strike", "target", NEAR);
        assertThat(near.has("refusal")).isFalse();
        assertThat(near.path("distance").asDouble()).isEqualTo(
                0.7 - 2 * entity(MINE).radius(), within(1e-9)).isLessThan(near.path("reach").asDouble());
        assertThat(only("strike", "target", BEHIND).path("refusal").asString()).isEqualTo("too-far");
        assertThat(optionsOf("strike")).as("not itself, nor the pillar, which has no hp").hasSize(2);
    }

    @Test
    void aThrowIsOfferedForEachThingMadeForItAndNotPastAPillar() throws Exception {
        assertThat(optionsOf("throw")).allSatisfy(option ->
                assertThat(option.path("params").path("item").asString()).isEqualTo(DAGGER));
        assertThat(only("throw", "target", NEAR).has("refusal")).isFalse();
        assertThat(only("throw", "target", BEHIND).path("refusal").asString()).isEqualTo("in-the-way");
    }

    @Test
    void itemsAreOfferedForWhatCanBeDoneWithThem() throws Exception {
        assertThat(only("pick-up", "item", SWORD).has("refusal")).isFalse();
        assertThat(only("pick-up", "item", FAR_SWORD).path("refusal").asString()).isEqualTo("too-far");
        assertThat(optionsOf("drop")).hasSize(2);
        assertThat(optionsOf("equip")).as("neither is worn").hasSize(2);
        assertThat(optionsOf("unequip")).isEmpty();
        assertThat(optionsOf("equip").getFirst().has("distance")).isFalse();
    }

    @Test
    void whatIsOfferedStarts() throws Exception {
        waits(WorldIds.ORBITER, ORBITAL);
        JsonNode offered = only("equip", "item", CAP);
        String spec = "{\"type\":\"equip\",\"params\":" + offered.path("params") + "}";
        HttpResponse<String> done = postIntent("{\"entity\":\"" + MINE + "\",\"actionSpec\":" + spec + "}",
                TestSupport.validToken());
        assertThat(done.statusCode()).as(done.body()).isEqualTo(200);
    }

    /** Fog is for a player: a hero, who has struck out beside the goblin and is then somewhere else. */
    @Test
    void itTellsNothingOfWhatIsOutOfSight() throws Exception {
        insertHero();
        tx.executeWithoutResult(_ -> store.update(entity(HERO).withAttributes(new Attributes(1.0, 3.0, 3.0, 3.0))
                .withActions(List.of("step", "wait", "strike"))));
        waits(HERO, TestSupport.validToken());
        assertThat(optionsOf(HERO, "strike")).as("both goblins in the open").hasSizeGreaterThan(1);

        tx.executeWithoutResult(_ -> store.update(entity(HERO).withPosition(new Position(500.0, 500.0))));
        waits(WorldIds.ORBITER, ORBITAL);
        assertThat(optionsOf(HERO, "strike")).as("they are only remembered").isEmpty();
        assertThat(options(NEAR, TestSupport.validToken()).statusCode()).isEqualTo(404);
    }

    private void waits(String entity, String token) throws Exception {
        HttpResponse<String> waited = postIntent(waitIntent(entity, 1.0), token);
        assertThat(waited.statusCode()).as(waited.body()).isEqualTo(200);
    }

    @Test
    void itNeedsATokenAndAnEntity() throws Exception {
        assertThat(options(MINE, null).statusCode()).isEqualTo(401);
        assertThat(get(port, "/api/world/options", TestSupport.validToken()).statusCode()).isEqualTo(400);
        assertThat(options(WorldIds.AREA, TestSupport.validToken()).statusCode()).isEqualTo(404);
    }
}
