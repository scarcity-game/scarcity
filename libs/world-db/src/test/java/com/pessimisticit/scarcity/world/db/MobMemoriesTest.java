package com.pessimisticit.scarcity.world.db;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.LastSeen;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** What mobs remember, in its own table (docs/actions.md, "Memory"; #1552). */
class MobMemoriesTest extends DbTest {

    private static final Random IDS = new Random();
    private static final Memory SEEN = new Memory(List.of(
            new LastSeen("entity:00000000-0000-4000-8000-0000000000f1", new Position(1.5, 2.5), 7.25)));

    private final MobMemories mobMemories = new MobMemories(JDBC);
    private final String area = Ids.newId(ResourceKind.AREA, IDS);
    private final String goblin = Ids.newId(ResourceKind.ENTITY, IDS);

    private void makeTheGoblin() {
        tx.executeWithoutResult(_ -> {
            String game = Ids.newId(ResourceKind.GAME, IDS);
            resourceStore.create(new Game("game").withId(game), null);
            resourceStore.create(new Area("area", 0.0).withId(area), game);
            Entity made = Prototypes.get("goblin").withPosition(new Position(0.0, 0.0));
            resourceStore.create(made.withId(goblin), area);
        });
    }

    private void remember(String mob, Memory memory) {
        tx.executeWithoutResult(_ -> {
            AreaMemories memories = mobMemories.load(area);
            memories.put(mob, memory);
            mobMemories.save(memories);
        });
    }

    @Test
    void aMemoryIsKeptAndReplacedAndIsNotInTheResource() {
        makeTheGoblin();
        assertThat(mobMemories.load(area).of(goblin)).isEqualTo(Memory.NONE);
        remember(goblin, SEEN);
        assertThat(mobMemories.load(area).of(goblin)).isEqualTo(SEEN);
        assertThat(WorldJson.toJson(resourceStore.get(goblin).orElseThrow())).doesNotContain("lastSeen");
        remember(goblin, Memory.NONE);
        assertThat(mobMemories.load(area).of(goblin)).isEqualTo(Memory.NONE);
    }

    @Test
    void aRolledBackAdvanceSavesNothing() {
        makeTheGoblin();
        tx.executeWithoutResult(status -> {
            AreaMemories memories = mobMemories.load(area);
            memories.put(goblin, SEEN);
            mobMemories.save(memories);
            status.setRollbackOnly();
        });
        assertThat(mobMemories.load(area).of(goblin)).isEqualTo(Memory.NONE);
    }

    @Test
    void aMobThatIsGoneHasNoMemory() {
        makeTheGoblin();
        // Made and destroyed in one advance: never stored.
        remember("entity:00000000-0000-4000-8000-0000000000f9", SEEN);
        remember(goblin, SEEN);
        tx.executeWithoutResult(_ -> resourceStore.applyChildren(area, List.of(), List.of(goblin), null));
        assertThat(JDBC.queryForObject("SELECT count(*) FROM mob_memory WHERE entity IN (?, ?)", Integer.class, goblin,
                "entity:00000000-0000-4000-8000-0000000000f9")).isZero();
    }
}
