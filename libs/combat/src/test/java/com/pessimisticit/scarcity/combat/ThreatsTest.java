package com.pessimisticit.scarcity.combat;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.combat.Threats.Grade;
import com.pessimisticit.scarcity.combat.Threats.Threat;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.FakeContext;
import com.pessimisticit.scarcity.world.model.rules.ScriptedRandom;
import com.pessimisticit.scarcity.world.model.rules.TestArea;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** How dangerous each creature in sight is to one, as both are now. */
class ThreatsTest {

    private static final String SELF = "entity:00000000-0000-4000-8000-000000000020";
    private static final String FOE = "entity:00000000-0000-4000-8000-000000000021";

    private static Entity mob(String species, String id, double x) {
        return Prototypes.standard().get(species).withPosition(new Position(x, 4.0)).withId(id);
    }

    private static List<Threat> threats(Entity self, Entity foe) {
        FakeContext view = new FakeContext(TestArea.ROOM, Map.of(SELF, self, FOE, foe), new ScriptedRandom());
        return new Threats(new Actor(SELF, self, view)).all();
    }

    @Test
    void itFollowsHowMuchLongerOneLastsWhereverTheyStand() {
        Entity goblin = mob("goblin", SELF, 2.0);
        assertThat(threats(goblin, mob("giant-rat", FOE, 9.0))).extracting(Threat::threat).containsExactly(Grade.EASY);
        assertThat(threats(goblin, mob("goblin", FOE, 9.0))).extracting(Threat::threat).containsExactly(Grade.HARD);
        assertThat(threats(goblin, mob("troll", FOE, 9.0))).extracting(Threat::threat).containsExactly(Grade.DEADLY);
    }

    @Test
    void itIsAsBothAreNow() {
        Entity goblin = mob("goblin", SELF, 2.0);
        Entity foe = mob("goblin", FOE, 3.0);
        Threat whole = threats(goblin, foe).getFirst();
        assertThat(threats(goblin.withHp(goblin.hp() / 2), foe).getFirst().threat()).isEqualTo(Grade.DEADLY);
        Threat hurt = threats(goblin, foe.withHp(foe.hp() / 4)).getFirst();
        assertThat(hurt.threat()).isEqualTo(Grade.EASY);
        assertThat(hurt.lasts()).as("it still strikes as hard").isEqualTo(whole.lasts());
    }

    @Test
    void oneThatCannotStrikeIsEasyAndHasNoTimeOneLastsAgainstIt() {
        Threat harmless = threats(mob("goblin", SELF, 2.0), mob("goblin", FOE, 3.0).withAttributes(null)).getFirst();
        assertThat(harmless.threat()).isEqualTo(Grade.EASY);
        assertThat(harmless.lasts()).isNull();
        assertThat(harmless.foeLasts()).isPositive();
    }
}
