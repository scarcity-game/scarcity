package com.pessimisticit.scarcity.world.db;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.Heard;
import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.LastSeen;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.TurnRequest;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.Noise;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** What mobs remember, in its own table (docs/actions.md, "Memory"; #1552). */
class MobMemoriesTest extends DbTest {

    private static final Random IDS = new Random();
    private static final Memory SEEN = new Memory(List.of(
            new LastSeen("entity:00000000-0000-4000-8000-0000000000f1", new Position(1.5, 2.5), 7.25)), null);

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

    private static TurnRequest turn(String mob, Memory memory, Cell... cells) {
        return TurnRequest.builder().area("area").entity(mob).self(Prototypes.get("goblin").withId(mob))
                .cells(List.of(cells)).memory(memory).build();
    }

    /** A cell of {@link #area}, stored; or only made, never stored. */
    private Cell cell(boolean stored) {
        List<Position> square = List.of(new Position(0.0, 0.0), new Position(1.0, 0.0), new Position(1.0, 1.0),
                new Position(0.0, 1.0));
        Cell cell = Cell.of(Ids.newId(ResourceKind.CELL, IDS), Cell.Kind.FLOOR, square,
                Collections.nCopies(4, new Cell.Neighbour(null, null)), 0.5);
        if (stored) {
            tx.executeWithoutResult(_ -> resourceStore.create(cell, area));
        }
        return cell;
    }

    @Test
    void aMobKnowsTheCellsItHasSeenAndNoOthers() {
        makeTheGoblin();
        Cell seen = cell(true);
        Cell unseen = cell(true);
        Cell gone = cell(false);
        assertThat(mobMemories.load(area).knows(goblin, seen.id())).as("not even where it was made").isFalse();
        tx.executeWithoutResult(_ -> {
            AreaMemories memories = mobMemories.load(area);
            memories.learn(turn(goblin, Memory.NONE, seen, gone), null);
            assertThat(memories.knows(goblin, seen.id())).as("within the advance too").isTrue();
            mobMemories.save(memories);
        });
        assertThat(mobMemories.load(area).knows(goblin, seen.id())).isTrue();
        assertThat(mobMemories.load(area).knows(goblin, unseen.id())).isFalse();
        assertThat(mobMemories.load(area).knows(goblin, gone.id())).as("never stored").isFalse();

        // A cell that goes is forgotten, and seeing it again is no error.
        tx.executeWithoutResult(_ -> resourceStore.applyChildren(area, List.of(), List.of(seen.id()), null));
        assertThat(mobMemories.load(area).knows(goblin, seen.id())).isFalse();
    }

    private void remember(String mob, Memory memory) {
        tx.executeWithoutResult(_ -> {
            AreaMemories memories = mobMemories.load(area);
            memories.learn(turn(mob, memory), null);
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
    void aMindIsKeptUntilAnotherIsAnsweredAndTakenBackWhenItsAnswerIsRefused() {
        makeTheGoblin();
        Mind hunt = new Mind(Mind.Mode.HUNT, 1.0, 0.3, null);
        Mind flee = new Mind(Mind.Mode.FLEE, 2.0, 0.3, new Position(1.0, 1.0));
        tx.executeWithoutResult(_ -> {
            AreaMemories memories = mobMemories.load(area);
            memories.learn(turn(goblin, SEEN), hunt);
            memories.learn(turn(goblin, memories.of(goblin)), null);
            assertThat(memories.of(goblin).mind()).as("an answer without one leaves it").isEqualTo(hunt);
            memories.learn(turn(goblin, memories.of(goblin)), flee);
            memories.takeBack(goblin);
            mobMemories.save(memories);
        });
        assertThat(mobMemories.load(area).of(goblin)).isEqualTo(SEEN.withMind(hunt));
    }

    @Test
    void whatAMobHeardIsSavedWithNoTurnOfItsOwnAndStaysWhenAnAnswerIsRefused() {
        makeTheGoblin();
        Heard noise = new Heard(Noise.Kind.YELL, 2.5, null, 7.5);
        tx.executeWithoutResult(_ -> {
            AreaMemories memories = mobMemories.load(area);
            memories.hear(goblin, noise);
            memories.hear("entity:00000000-0000-4000-8000-0000000000f8", noise);
            mobMemories.save(memories);
        });
        assertThat(mobMemories.load(area).of(goblin)).isEqualTo(Memory.NONE.hearing(noise));
        assertThat(JDBC.queryForObject("SELECT count(*) FROM mob_memory WHERE entity = ?", Integer.class,
                "entity:00000000-0000-4000-8000-0000000000f8")).as("made and destroyed in the advance").isZero();

        AreaMemories memories = mobMemories.load(area);
        memories.learn(turn(goblin, memories.of(goblin)), new Mind(Mind.Mode.HUNT, 1.0, null, null));
        memories.hear(goblin, noise);
        memories.takeBack(goblin);
        assertThat(memories.of(goblin)).isEqualTo(Memory.NONE.hearing(noise).hearing(noise));
    }

    @Test
    void aRolledBackAdvanceSavesNothing() {
        makeTheGoblin();
        tx.executeWithoutResult(status -> {
            AreaMemories memories = mobMemories.load(area);
            memories.learn(turn(goblin, SEEN), null);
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
