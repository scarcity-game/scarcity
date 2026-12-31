package com.pessimisticit.scarcity.world.play;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.TestRoom;
import com.pessimisticit.scarcity.world.TestSupport;
import com.pessimisticit.scarcity.world.WorldTest;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** {@code GET /api/world/sheet} (docs/actions.md, "Sheet"). */
class SheetApiTest extends WorldTest {

    private static final String GOBLIN = "entity:00000000-0000-4000-8000-0000000000e1";
    /** One that the hero sees only once it has gone there. */
    private static final String NEAR = "entity:00000000-0000-4000-8000-0000000000e2";

    private static final String CAP = "item:00000000-0000-4000-8000-0000000000e8";
    private static final String SWORD = "item:00000000-0000-4000-8000-0000000000e5";
    private static final String PEBBLE = "item:00000000-0000-4000-8000-0000000000e6";
    private static final String THEIRS = "item:00000000-0000-4000-8000-0000000000e7";

    private HttpResponse<String> sheet(String entity, String token) throws Exception {
        return get(port, "/api/world/sheet?entity=" + entity, token);
    }

    /** A goblin the user plays, struck to 1 hp 5 seconds before the area's time, 0. */
    private Creature insertStruckGoblin() {
        Entity goblin = ((Creature) Prototypes.standard().get("goblin").withPosition(new Position(2.0, 2.0))
                .withAttributes(new Attributes(1.5, 4.0, 5.0, 1.0))).struck(1.0, -5.0)
                .withController(new Controller.User(SUB))
                .withActions(List.of("step", "wait", "strike", "equip", "unequip")).withId(HERO);
        tx.executeWithoutResult(transaction -> store.create(goblin, TestRoom.AREA));
        return (Creature) goblin;
    }

    @Test
    void theSheetIsAsOfTheAreasTimeAndChangesNothing() throws Exception {
        Creature goblin = insertStruckGoblin();
        HttpResponse<String> response = sheet(HERO, TestSupport.validToken());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        JsonNode body = json(response);
        assertThat(body.path("time").asDouble()).isZero();
        assertThat(body.path("health").path("hp").asDouble()).isEqualTo(goblin.asOf(0.0).hp()).isGreaterThan(1.0);
        JsonNode rate = body.path("health").path("hpPerSecond");
        assertThat(rate.path("value").asDouble()).isEqualTo(goblin.hpPerSecond());
        assertThat(rate.path("steps").get(0).path("label").asText()).isEqualTo("share-of-max-hp");
        assertThat(rate.path("steps").get(1).path("operation").asText()).isEqualTo("multiply");
        assertThat(body.path("level").path("level").asInt()).isEqualTo(1);
        assertThat(body.path("actions").get(2).path("action").asText()).isEqualTo("strike");
        assertThat(body.path("defence").path("mitigation")).hasSize(3);
        assertThat(resource(HERO).version()).isEqualTo(1);
        assertThat(BATCHES).isEmpty();
    }

    private void insertItem(String prototype, String id, String holder) {
        Item item = ItemPrototypes.standard().get(prototype).withId(id);
        tx.executeWithoutResult(_ -> store.create(item, holder));
    }

    private HttpResponse<String> preview(String query) throws Exception {
        return get(port, "/api/world/sheet?entity=" + HERO + "&" + query, TestSupport.validToken());
    }

    @Test
    void aPreviewIsTheSheetWithTheItemOnOrOffAndStoresNothing() throws Exception {
        insertStruckGoblin();
        insertItem("short-sword", SWORD, HERO);
        long holding = resource(HERO).version();
        BATCHES.clear();
        JsonNode on = json(preview("equip=" + SWORD));
        assertThat(on.path("unequipped")).isEmpty();
        assertThat(on.has("unequipped")).isTrue();
        assertThat(on.toString()).contains("short sword");
        assertThat(json(sheet(HERO, TestSupport.validToken())).has("unequipped")).isFalse();
        assertThat(resource(SWORD).version()).isEqualTo(1);
        assertThat(resource(HERO).version()).isEqualTo(holding);
        assertThat(BATCHES).isEmpty();

        Item cap = (Item) ((Equippable) ItemPrototypes.standard().get("leather-cap")).withEquipped(true);
        tx.executeWithoutResult(_ -> store.create(cap.withId(CAP), HERO));
        JsonNode off = json(preview("unequip=" + CAP));
        assertThat(off.path("unequipped").get(0).asString()).isEqualTo(CAP);
    }

    @Test
    void whatCannotBePreviewedIsRefused() throws Exception {
        insertStruckGoblin();
        insertMob(GOBLIN, new Position(3.0, 2.0));
        insertItem("short-sword", SWORD, HERO);
        insertItem("pebble", PEBBLE, HERO);
        insertItem("short-sword", THEIRS, GOBLIN);
        String unknown = "item:00000000-0000-4000-8000-0000000000fe";

        assertThat(preview("equip=" + SWORD + "&unequip=" + SWORD).statusCode()).isEqualTo(400);
        assertThat(preview("equip=" + PEBBLE).statusCode()).as("goes in no slot").isEqualTo(400);
        assertThat(preview("unequip=" + SWORD).statusCode()).as("not worn").isEqualTo(400);
        for (String item : List.of(THEIRS, unknown)) {
            HttpResponse<String> refused = preview("equip=" + item);
            assertThat(refused.statusCode()).isEqualTo(400);
            assertThat(json(refused).path("error").asString()).isEqualTo("item: it carries no item " + item);
        }
        assertThat(get(port, "/api/world/sheet?entity=" + NEAR + "&equip=" + SWORD, TestSupport.validToken())
                .statusCode()).isEqualTo(404);
    }

    @Test
    void itIsForWhoeverIsServedTheEntity() throws Exception {
        insertStruckGoblin();
        String token = TestSupport.validToken();
        assertThat(sheet(HERO, null).statusCode()).isEqualTo(401);
        assertThat(get(port, "/api/world/sheet", token).statusCode()).isEqualTo(400);
        assertThat(sheet(HERO, STRANGER).statusCode()).isEqualTo(200);
        assertThat(sheet(TestRoom.HERMIT, token).statusCode()).isEqualTo(200);
        assertThat(sheet("entity:00000000-0000-4000-8000-0000000000ff", token).statusCode()).isEqualTo(404);
        assertThat(sheet(TestRoom.AREA, token).statusCode()).isEqualTo(404);
    }

    /** A goblin nobody plays, so that it gets no turn. */
    private void insertMob(String id, Position position) {
        Entity mob = Prototypes.standard().get("goblin").withPosition(position).withController(null).withId(id);
        tx.executeWithoutResult(_ -> store.create(mob, TestRoom.AREA));
    }

    private int oddsStatus(String striker, String target) throws Exception {
        return get(port, "/api/world/odds/strike?striker=" + striker + "&target=" + target, TestSupport.validToken())
                .statusCode();
    }

    /** That nobody is told of {@code id} now, whichever way round the odds are asked. */
    private void assertHidden(String id) throws Exception {
        HttpResponse<String> hidden = sheet(id, TestSupport.validToken());
        assertThat(hidden.statusCode()).isEqualTo(404);
        assertThat(json(hidden).path("error").asText()).isEqualTo("unknown entity " + id);
        assertThat(oddsStatus(id, NEAR)).isEqualTo(404);
        assertThat(oddsStatus(NEAR, id)).isEqualTo(422);
    }

    private void acts(String entity, String token) throws Exception {
        HttpResponse<String> response = postIntent(waitIntent(entity, 1.0), token);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
    }

    @Test
    void aMobHasASheetWhileItIsInSightAndNoneOnceItIsOnlyRemembered() throws Exception {
        String token = TestSupport.validToken();
        insertHero();
        insertMob(GOBLIN, new Position(3.0, 2.0));
        insertMob(NEAR, new Position(500.0, 500.0));
        acts(HERO, token);
        assertThat(sheet(GOBLIN, token).statusCode()).isEqualTo(200);
        assertThat(sheet(GOBLIN, token).body()).doesNotContain("mind", "memory", "controller", "foes", "behaviour");
        assertThat(sheet(NEAR, token).statusCode()).as("never seen").isEqualTo(404);

        // The hero is somewhere else now, beside the other goblin; the first is remembered where it was.
        tx.executeWithoutResult(_ -> store.update(entity(HERO).withPosition(new Position(501.0, 500.0))));
        acts(TestRoom.HERMIT, SERVICE);
        assertThat(json(get(port, "/api/world/resources/" + GOBLIN, token)).path("remembered").asBoolean()).isTrue();
        assertHidden(GOBLIN);
        assertThat(sheet(NEAR, token).statusCode()).isEqualTo(200);
    }
}
