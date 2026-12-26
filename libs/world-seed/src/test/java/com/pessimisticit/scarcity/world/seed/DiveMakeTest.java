package com.pessimisticit.scarcity.world.seed;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Owner;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** A dive game a user starts (#504): new ids, its owner, the diver up for {@code diver}. */
class DiveMakeTest {

    private static final LevelShape.Ranges SMALL = new LevelShape.Ranges(20.0, 30.0, 15.0, 22.0, 1.0, 1.3);
    private static final Owner OWNER = new Owner("0b5c8a5e-3f0e-4c4e-9a0a-8f1f6f1f2f3f", "alice");

    private static DungeonStart make(long seed) {
        SplittableRandom rng = new SplittableRandom(seed);
        return new DiveGame("abc123").make(OWNER, new Levels(SMALL, SpawnTable.of(SpawnTable.DUNGEON)).make(0, rng),
                rng);
    }

    @Test
    void theUserOwnsItAndTheDiverIsUpForTheDiverService() {
        DungeonStart dive = make(1);
        assertThat(dive.game().owner()).isEqualTo(OWNER);
        assertThat(dive.game().seed().build()).isEqualTo("abc123");
        assertThat(dive.area().depth()).isZero();
        assertThat(dive.area().activeEntity().entity()).isEqualTo(dive.traveller().creature().id());
        assertThat(dive.traveller().creature().controller()).isEqualTo(new Controller.Service("diver"));
        assertThat(dive.area().pending()).extracting(turn -> turn.entity()).isSorted()
                .containsExactlyInAnyOrderElementsOf(dive.mobs().stream().map(mob -> mob.creature().id()).toList())
                .isNotEmpty();
        assertThat(dive.traveller().creature().position()).isEqualTo(dive.level().up());
    }

    @Test
    void everyIdIsNewAndNoneIsTheSeededDiveGames() {
        DungeonStart dive1 = make(1);
        DungeonStart dive2 = make(2);
        assertThat(dive1.game().id()).startsWith("game:")
                .isNotEqualTo(dive2.game().id())
                .isNotEqualTo(WorldIds.DIVE_GAME);
        assertThat(dive1.area().id()).startsWith("area:")
                .isNotEqualTo(dive2.area().id())
                .isNotEqualTo(WorldIds.DIVE_AREA);
        List<String> ids = Stream.of(Stream.of(dive1.stairsUp(), dive1.stairsDown(), dive1.traveller().creature()),
                dive1.mobs().stream().map(Inhabitant::creature), dive1.walls().stream(),
                dive1.finds().stream().map(FilledStash::stash))
                .flatMap(entities -> entities).map(Entity::id).toList();
        assertThat(ids).doesNotHaveDuplicates().allMatch(id -> id.startsWith("entity:"))
                .doesNotContain(WorldIds.DIVER, WorldIds.DIVE_MOBS.id(0));
    }
}
