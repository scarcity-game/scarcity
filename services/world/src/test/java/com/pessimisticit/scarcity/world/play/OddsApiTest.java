package com.pessimisticit.scarcity.world.play;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

import com.pessimisticit.scarcity.world.TestSupport;
import com.pessimisticit.scarcity.world.WorldTest;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.seed.WorldIds;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** {@code GET /api/world/odds/strike} and {@code …/throw} (docs/actions.md, "Odds"). */
class OddsApiTest extends WorldTest {

    private static final String GOBLIN = "entity:00000000-0000-4000-8000-0000000000fe";
    private static final String OTHER = "entity:00000000-0000-4000-8000-0000000000fd";

    private HttpResponse<String> odds(String query, String token) throws Exception {
        return get(port, "/api/world/odds/strike" + query, token);
    }

    private static String between(String striker, String target) {
        return "?striker=" + striker + "&target=" + target;
    }

    private void insertGoblin(String id) {
        Entity goblin = Prototypes.standard().get("goblin").withPosition(new Position(2.0, 2.0))
                .withAttributes(new Attributes(1.0, 4.0, 5.0, 1.0)).withId(id);
        tx.executeWithoutResult(transaction -> store.create(goblin, WorldIds.AREA));
    }

    @Test
    void theOddsOfAStrikeAreReadWithoutChangingAnything() throws Exception {
        insertGoblin(GOBLIN);
        insertGoblin(OTHER);
        long version = resource(OTHER).version();
        HttpResponse<String> response = odds(between(GOBLIN, OTHER), TestSupport.validToken());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        JsonNode body = json(response);
        assertThat(body.path("hit").path("chance").asDouble()).isStrictlyBetween(0.0, 1.0);
        assertThat(body.path("hit").path("sd").asDouble()).isEqualTo(0.7);
        assertThat(body.path("damage").path("mean").asDouble()).isPositive();
        assertThat(body.path("damage").path("sd").asDouble()).isPositive();
        assertThat(body.path("duration").asDouble()).isPositive();
        assertThat(resource(OTHER).version()).isEqualTo(version);
        assertThat(BATCHES).isEmpty();
    }

    @Test
    void eachRefusalHasItsStatus() throws Exception {
        insertGoblin(GOBLIN);
        String token = TestSupport.validToken();
        String nobody = "entity:00000000-0000-4000-8000-0000000000ff";
        assertThat(odds(between(GOBLIN, WorldIds.PILLAR), null).statusCode()).isEqualTo(401);
        HttpResponse<String> missing = odds("?striker=" + GOBLIN, token);
        assertThat(missing.statusCode()).isEqualTo(400);
        assertThat(json(missing).path("error").asText()).isEqualTo("target is required");
        assertThat(odds(between(nobody, GOBLIN), token).statusCode()).isEqualTo(404);
        assertThat(odds(between(WorldIds.AREA, GOBLIN), token).statusCode()).isEqualTo(404);
        assertThat(odds(between(GOBLIN, nobody), token).statusCode()).isEqualTo(422);
        assertThat(odds(between(GOBLIN, WorldIds.PILLAR), token).statusCode()).isEqualTo(422); // no hp
        assertThat(odds(between(WorldIds.PILLAR, GOBLIN), token).statusCode()).isEqualTo(422);
    }

    @Test
    void theThreatOfEachCreatureInSightAgreesWithTheOddsOfAStrike() throws Exception {
        insertGoblin(GOBLIN);
        insertGoblin(OTHER);
        String token = TestSupport.validToken();
        HttpResponse<String> response = get(port, "/api/world/odds/threats?entity=" + GOBLIN, token);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        assertThat(json(response).path("threats")).as("the pillar has no hp").hasSize(1);
        JsonNode threat = json(response).path("threats").get(0);
        assertThat(threat.path("entity").asString()).isEqualTo(OTHER);
        assertThat(threat.path("threat").asString()).as("one like itself").isEqualTo("hard");
        JsonNode blow = json(odds(between(GOBLIN, OTHER), token));
        assertThat(threat.path("foeLasts").asDouble()).isCloseTo(entity(OTHER).hp()
                * blow.path("duration").asDouble() / blow.path("hit").path("chance").asDouble()
                / blow.path("damage").path("mean").asDouble(), offset(1e-9));
        assertThat(resource(OTHER).version()).isEqualTo(1);

        assertThat(get(port, "/api/world/odds/threats?entity=" + GOBLIN, null).statusCode()).isEqualTo(401);
        assertThat(get(port, "/api/world/odds/threats", token).statusCode()).isEqualTo(400);
        assertThat(get(port, "/api/world/odds/threats?entity=entity:00000000-0000-4000-8000-0000000000ff", token)
                .statusCode()).isEqualTo(404);
        assertThat(get(port, "/api/world/odds/threats?entity=" + WorldIds.PILLAR, token).statusCode()).isEqualTo(422);
    }

    @Test
    void theOddsOfAThrowAreReadForWhatTheThrowerCarries() throws Exception {
        insertGoblin(GOBLIN);
        insertGoblin(OTHER);
        String token = TestSupport.validToken();
        Item dagger = ItemPrototypes.standard().get("dagger").withId("item:00000000-0000-4000-8000-0000000000fc");
        Item sword = ItemPrototypes.standard().get("longsword").withId("item:00000000-0000-4000-8000-0000000000fb");
        tx.executeWithoutResult(_ -> {
            store.create(dagger, GOBLIN);
            store.create(sword, GOBLIN);
        });
        String query = "/api/world/odds/throw?thrower=" + GOBLIN + "&target=" + OTHER + "&item=";
        HttpResponse<String> response = get(port, query + dagger.id(), token);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        JsonNode body = json(response);
        assertThat(body.path("hit").path("chance").asDouble()).isStrictlyBetween(0.0, 1.0);
        assertThat(body.path("damage").path("mean").asDouble()).isPositive();
        assertThat(body.path("duration").asDouble()).isPositive();
        assertThat(body.path("range").asDouble()).isGreaterThan(body.path("distance").asDouble());

        HttpResponse<String> refused = get(port, query + sword.id(), token);
        assertThat(refused.statusCode()).isEqualTo(422);
        assertThat(json(refused).path("error").asText()).contains("isn't made to be thrown");
        assertThat(get(port, query + "item:00000000-0000-4000-8000-0000000000fa", token).statusCode()).isEqualTo(422);
        assertThat(get(port, "/api/world/odds/throw?thrower=" + GOBLIN + "&target=" + OTHER, token).statusCode())
                .isEqualTo(400);
    }
}
