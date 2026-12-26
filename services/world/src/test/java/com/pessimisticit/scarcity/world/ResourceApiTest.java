package com.pessimisticit.scarcity.world;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.resourcemodel.VersionChecksum;
import com.pessimisticit.scarcity.world.seed.WorldIds;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** The resource API over the seeded test area, JWT enforcement, and actuator. */
class ResourceApiTest extends WorldTest {

    @Test
    void theApiRequiresAValidJwt() throws Exception {
        assertThat(get(port, "/api/world/resources?type=game", null).statusCode()).isEqualTo(401);
        HttpResponse<String> response = get(port, "/api/world/resources?type=game", "not.a.jwt");
        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.body()).isEmpty();
        // Signed by a key the JWKS doesn't have, wrong issuer, expired.
        assertThat(get(port, "/api/world/resources?type=game",
                TestSupport.token(TestSupport.OTHER_KEY, "scarcity-auth", 60_000)).statusCode()).isEqualTo(401);
        assertThat(get(port, "/api/world/resources?type=game",
                TestSupport.token(TestSupport.KEY, "someone-else", 60_000)).statusCode()).isEqualTo(401);
        assertThat(get(port, "/api/world/resources?type=game",
                TestSupport.token(TestSupport.KEY, "scarcity-auth", -120_000)).statusCode()).isEqualTo(401);
        assertThat(get(port, "/api/world/resources/" + WorldIds.ORBITER, null).statusCode()).isEqualTo(401);
        assertThat(get(port, "/api/world/anything/else", null).statusCode()).isEqualTo(401);
    }

    @Test
    void theSeededTestAreaIsServedWithETags() throws Exception {
        String tok = TestSupport.validToken();
        JsonNode games = json(get(port, "/api/world/resources?type=game", tok));
        assertThat(games.path("items")).hasSize(2);
        assertThat(idAt(games, 0)).isEqualTo(WorldIds.GAME);
        assertThat(idAt(games, 1)).isEqualTo(WorldIds.DIVE_GAME);
        assertThat(games.path("items").get(1).path("seed").path("build").asText())
                .as("the dive game's seed names this build (world.build.sha)").isEqualTo("abc1234");
        assertThat(games.path("items").get(1).path("materialPatterns").path("granite").isTextual()).isTrue();
        assertThat(games.path("items").get(0).has("seed")).as("the test game is hand-built").isFalse();

        JsonNode areas = json(get(port, "/api/world/resources/" + WorldIds.GAME + "/children?type=area", tok));
        assertThat(areas.path("items")).hasSize(1);
        assertThat(idAt(areas, 0)).isEqualTo(WorldIds.AREA);

        JsonNode ents = json(get(port, "/api/world/resources/" + WorldIds.AREA + "/children", tok));
        assertThat(ents.path("items")).hasSize(6);
        assertThat(idAt(ents, 0)).isEqualTo(WorldIds.PILLAR);
        assertThat(idAt(ents, 1)).isEqualTo(WorldIds.ORBITER);
        assertThat(ents.path("items").get(2).path("prototype").asText()).isEqualTo("wall");
        assertThat(ents.path("items").get(2).path("polygon")).hasSize(4);

        HttpResponse<String> one = get(port, "/api/world/resources/" + WorldIds.ORBITER, tok);
        assertThat(one.statusCode()).isEqualTo(200);
        String etag = one.headers().firstValue("ETag").orElseThrow();
        assertThat(etag).isEqualTo("\"" + json(one).path("version").asLong() + "\"");
        assertThat(get(port, "/api/world/resources/" + WorldIds.ORBITER, tok, "If-None-Match", etag).statusCode())
                .isEqualTo(304);
        assertThat(get(port, "/api/world/resources/entity:00000000-0000-4000-8000-0000000000ff", tok)
                .statusCode()).isEqualTo(404);
    }

    /** The id of the item at {@code index} in a resource list. */
    private static String idAt(JsonNode resourceList, int index) {
        return resourceList.path("items").get(index).path("id").asText();
    }

    @Test
    void actuatorIsOpenOnTheManagementPortOnly() throws Exception {
        assertThat(mgmtPort).isNotEqualTo(port);
        assertThat(get(mgmtPort, "/actuator/health", null).statusCode()).isEqualTo(200);
        assertThat(get(mgmtPort, "/actuator/health/readiness", null).statusCode()).isEqualTo(200);
        HttpResponse<String> prometheusResponse = get(mgmtPort, "/actuator/prometheus", null);
        assertThat(prometheusResponse.statusCode()).isEqualTo(200);
        assertThat(prometheusResponse.body()).contains("jvm_memory");
        assertThat(get(port, "/actuator/health", null).statusCode()).isIn(401, 404);
    }

    @Test
    void versionsGiveTheAreaAndItsEntitiesWithTheirChecksumAndTheLogHead() throws Exception {
        String tok = TestSupport.validToken();
        JsonNode versionsNode = json(get(port, "/api/world/resources/" + WorldIds.AREA + "/versions", tok));

        assertThat(versionsNode.path("id").asText()).isEqualTo(WorldIds.AREA);
        assertThat(versionsNode.path("versions").has(WorldIds.AREA)).isTrue();
        assertThat(versionsNode.path("versions").has(WorldIds.ORBITER)).isTrue();
        assertThat(versionsNode.path("versions").has(WorldIds.PILLAR)).isTrue();
        Map<String, Long> versions = new HashMap<>();
        versionsNode.path("versions").properties()
                .forEach(entry -> versions.put(entry.getKey(), entry.getValue().asLong()));
        assertThat(versionsNode.path("checksum").asText()).isEqualTo(VersionChecksum.of(versions)
                .hex());
        assertThat(versionsNode.path("logSeq").isNumber()).as("the seeded area has a log head").isTrue();
        assertThat(get(port, "/api/world/resources/" + WorldIds.AREA + "/versions", null).statusCode())
                .isEqualTo(401);
    }
}
