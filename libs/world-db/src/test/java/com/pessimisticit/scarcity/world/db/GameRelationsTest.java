package com.pessimisticit.scarcity.world.db;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.engine.AreaSnapshot;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Faction;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The faction relations an area is loaded and advanced under: its game's (docs/creatures.md, "Factions"). */
class GameRelationsTest extends DbTest {

    private String areaIn(Game game) {
        String gameId = Ids.newId(ResourceKind.GAME);
        String area = Ids.newId(ResourceKind.AREA);
        tx.executeWithoutResult(_ -> {
            resourceStore.create(game.withId(gameId), null);
            resourceStore.create(new Area("room", 0.0).withId(area), gameId);
        });
        return area;
    }

    @Test
    void anAreaIsLoadedWithItsGamesRelations() {
        Map<String, Faction> arena = Map.of("goblin", new Faction(List.of("beast")));
        String area = areaIn(new Game("Arena").withFactions(arena));
        AreaSnapshot snapshot = tx.execute(_ -> areaRepository.load(area));
        assertThat(snapshot.factions()).isEqualTo(arena);
    }

    @Test
    void aGameWithNoRelationsOfItsOwnPlaysByTheStandardOnes() {
        String area = areaIn(new Game("Dive game"));
        AreaSnapshot snapshot = tx.execute(_ -> areaRepository.load(area));
        assertThat(snapshot.factions()).isEqualTo(Factions.standard());
    }

    @Test
    void anAreaWithNoGameIsLoadedWithTheStandardRelations() {
        String area = Ids.newId(ResourceKind.AREA);
        tx.executeWithoutResult(_ -> resourceStore.create(new Area("loose", 0.0).withId(area), null));
        AreaSnapshot snapshot = tx.execute(_ -> areaRepository.load(area));
        assertThat(snapshot.factions()).isEqualTo(Factions.standard());
    }
}
