package com.pessimisticit.scarcity.world.intelligence;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.TestRoom;
import com.pessimisticit.scarcity.world.TestSupport;
import com.pessimisticit.scarcity.world.WorldTest;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Turn;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.test.annotation.DirtiesContext;

/** Service principals' JWTs, {@code kind=service} (root AGENTS.md, "Auth"; #147). */
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ServiceTokenTest extends WorldTest {

    @Test
    void aServiceTokenPostsForTheEntityItsPrincipalControls() throws Exception {
        HttpResponse<String> response = postIntent(waitIntent(TestRoom.DIVER, 1.0), SERVICE);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        // The diver is the only controlled entity: idle again when its wait ends.
        assertThat(json(response).path("time").asDouble()).isEqualTo(1.0);
        assertThat(area().time()).isEqualTo(1.0);
        // It is up again, from the end of its wait (#148).
        Turn up = area().activeEntity();
        assertThat(up.entity()).isEqualTo(TestRoom.DIVER);
        assertThat(up.controller()).isEqualTo(new Controller.Service("diver"));
        assertThat(up.since()).isEqualTo(1.0);
        assertThat(area().pending()).isEmpty();
    }

    @Test
    void theIntentIsLoggedAsByTheServicePrincipal() throws Exception {
        assertThat(postIntent(waitIntent(TestRoom.DIVER, 1.0), SERVICE).statusCode()).isEqualTo(200);
        var entries = json(get(port, "/api/world/log?area=" + TestRoom.AREA + "&kind=intent", SERVICE))
                .path("entries");
        assertThat(entries).hasSize(1);
        assertThat(entries.get(0).path("controller").path("kind").asText()).isEqualTo("service");
        assertThat(entries.get(0).path("controller").path("principal").asText()).isEqualTo("diver");
    }

    @Test
    void aServiceTokenReadsLikeAUser() throws Exception {
        assertThat(get(port, "/api/world/resources?type=game", SERVICE).statusCode()).isEqualTo(200);
        assertThat(get(port, "/api/world/resources/" + TestRoom.DIVER, STRANGER).statusCode()).isEqualTo(200);
    }

    @Test
    void aServiceMayNotPostForAnEntityItsPrincipalDoesNotControl() throws Exception {
        insertHero();
        assertThat(postIntent(waitIntent(TestRoom.DIVER, 1.0), STRANGER).statusCode()).isEqualTo(403);
        // HERO is controlled by a user: no service may play it, even one whose sub is that user's.
        assertThat(postIntent(waitIntent(HERO, 1.0), SERVICE).statusCode()).isEqualTo(403);
        assertThat(postIntent(waitIntent(HERO, 1.0), TestSupport.serviceToken(SUB)).statusCode()).isEqualTo(403);
        assertThat(resource(HERO).version()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM area_log WHERE area_id = ?", Long.class, TestRoom.AREA))
                .isZero();
    }

    @Test
    void aUserTokenWhoseSubIsAPrincipalIsNotThatService() throws Exception {
        // No kind, and kind=user: both are the user "diver", which doesn't control the diver.
        for (String token : new String[] {
                TestSupport.userToken("diver"), TestSupport.serviceToken("diver", "user")}) {
            assertThat(postIntent(waitIntent(TestRoom.DIVER, 1.0), token).statusCode()).isEqualTo(403);
        }
        assertThat(resource(TestRoom.DIVER).version()).isEqualTo(2);
    }

    @Test
    void anUnknownKindIsA401() throws Exception {
        String admin = TestSupport.serviceToken("diver", "admin");
        assertThat(postIntent(waitIntent(TestRoom.DIVER, 1.0), admin).statusCode()).isEqualTo(401);
        assertThat(get(port, "/api/world/resources?type=game", admin).statusCode()).isEqualTo(401);
        assertThat(resource(TestRoom.DIVER).version()).isEqualTo(2);
    }

    @Test
    void anApiKeyIsAPlain401() throws Exception {
        HttpResponse<String> response = postIntentWith(waitIntent(TestRoom.DIVER, 1.0),
                "X-Api-Key", "diver-test-key-5f0c2a9e41d7");
        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.body()).isEmpty();
        assertThat(resource(TestRoom.DIVER).version()).isEqualTo(2);
    }
}
