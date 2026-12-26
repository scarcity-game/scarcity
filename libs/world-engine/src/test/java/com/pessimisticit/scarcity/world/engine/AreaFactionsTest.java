package com.pessimisticit.scarcity.world.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Faction;
import com.pessimisticit.scarcity.world.model.Factions;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The faction relations the rules see in an advance are the snapshot's. */
class AreaFactionsTest {

    @Test
    void theRulesSeeTheSnapshotsRelationsAndTheStandardOnesWithNone() {
        AreaSnapshot standard = Room.walled(10.0).snapshot();
        assertThat(new AreaRun(standard).factions()).isEqualTo(Factions.standard());

        Factions own = new Factions(Map.of("goblin", new Faction(List.of("vermin"))));
        AreaSnapshot custom = new AreaSnapshot(standard.area(), standard.entities(), standard.items(), standard.roots(),
                standard.cells(), own);
        assertThat(new AreaRun(custom).factions()).isEqualTo(own);
    }
}
