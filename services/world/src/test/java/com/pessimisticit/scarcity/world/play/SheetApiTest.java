package com.pessimisticit.scarcity.world.play;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.TestSupport;
import com.pessimisticit.scarcity.world.WorldTest;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.seed.WorldIds;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** {@code GET /api/world/sheet} (docs/actions.md, "Sheet"). */
class SheetApiTest extends WorldTest {

    private static final String GOBLIN = "entity:00000000-0000-4000-8000-0000000000e1";
    /** One that the hero sees only once it has gone there. */
    private static final String NEAR = "entity:00000000-0000-4000-8000-0000000000e2";

    private HttpResponse<String> sheet(String entity, String token) throws Exception {
        return get(port, "/api/world/sheet?entity=" + entity, token);
    }

    /** A goblin the user plays, struck to 1 hp 5 seconds before the area's time, 0. */
    private Creature insertStruckGoblin() {
        Entity goblin = ((Creature) Prototypes.standard().get("goblin").withPosition(new Position(2.0, 2.0))
                .withAttributes(new Attributes(1.5, 4.0, 5.0, 1.0))).struck(1.0, -5.0)
                .withController(new Controller.User(SUB)).withId(HERO);
        tx.executeWithoutResult(transaction -> store.create(goblin, WorldIds.AREA));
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
        JsonNode fullRate = body.path("health").path("fullHpPerSecond");
        assertThat(fullRate.path("value").asDouble()).isEqualTo(goblin.hpPerSecond());
        assertThat(fullRate.path("steps").get(0).path("label").asText()).isEqualTo("max-hp");
        assertThat(fullRate.path("steps").get(1).path("operation").asText()).isEqualTo("multiply");
        assertThat(body.path("level").path("level").asInt()).isEqualTo(1);
        assertThat(body.path("actions").get(2).path("action").asText()).isEqualTo("strike");
        assertThat(body.path("defence").path("mitigation")).hasSize(3);
        assertThat(resource(HERO).version()).isEqualTo(1);
        assertThat(BATCHES).isEmpty();
    }

    @Test
    void itIsForWhoeverIsServedTheEntity() throws Exception {
        insertStruckGoblin();
        String token = TestSupport.validToken();
        assertThat(sheet(HERO, null).statusCode()).isEqualTo(401);
        assertThat(get(port, "/api/world/sheet", token).statusCode()).isEqualTo(400);
        assertThat(sheet(HERO, STRANGER).statusCode()).isEqualTo(200);
        assertThat(sheet(WorldIds.ORBITER, token).statusCode()).isEqualTo(200);
        assertThat(sheet("entity:00000000-0000-4000-8000-0000000000ff", token).statusCode()).isEqualTo(404);
        assertThat(sheet(WorldIds.AREA, token).statusCode()).isEqualTo(404);
    }

    /** A goblin nobody plays, so that it gets no turn. */
    private void insertMob(String id, Position position) {
        Entity mob = Prototypes.standard().get("goblin").withPosition(position).withController(null).withId(id);
        tx.executeWithoutResult(_ -> store.create(mob, WorldIds.AREA));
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
        acts(WorldIds.ORBITER, ORBITAL);
        assertThat(json(get(port, "/api/world/resources/" + GOBLIN, token)).path("remembered").asBoolean()).isTrue();
        assertHidden(GOBLIN);
        assertThat(sheet(NEAR, token).statusCode()).isEqualTo(200);
    }
}
