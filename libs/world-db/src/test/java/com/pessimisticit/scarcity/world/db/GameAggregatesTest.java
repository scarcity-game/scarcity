package com.pessimisticit.scarcity.world.db;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.combat.Throw;
import com.pessimisticit.scarcity.world.engine.AdvanceResult;
import com.pessimisticit.scarcity.world.engine.Intent;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.ClosedBecause;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Test;

/** A game's totals, as its advances add to them, and its notable events (docs/games.md; #506). */
class GameAggregatesTest extends DbTest {

    private final GameAggregates gameAggregates = new GameAggregates(JDBC);
    private final RandomGenerator rng = new SplittableRandom(3);
    private final Room room;
    private final String game;

    GameAggregatesTest() {
        this.room = new Room(resourceStore, tx);
        this.game = ResourceKind.GAME.newId();
        tx.executeWithoutResult(_ -> resourceStore.create(new Game("g").withId(game), null));
        JDBC.update("UPDATE resources SET parent_id = ? WHERE id = ?", game, room.area);
    }

    private Map<String, Double> totals() {
        return gameAggregates.of(game).orElseThrow().totals();
    }

    private AdvanceResult orbiter(ActionSpec spec) {
        return advance(room.area, Intent.of(room.orbiter, spec, Room.ORBITAL), rng, T0);
    }

    @Test
    void howFarAGamesOwnWentAddsUpOverItsAdvances() {
        orbiter(new ActionSpec("step", Room.object("{\"to\":{\"x\":8.0,\"y\":4.2}}")));
        orbiter(new ActionSpec("wait", Room.object("{\"duration\":1.0}")));
        assertThat(totals()).containsOnlyKeys("metresTravelled");
        assertThat(totals().get("metresTravelled")).isCloseTo(0.2, within(1e-9));
        orbiter(new ActionSpec("step", Room.object("{\"to\":{\"x\":8.0,\"y\":4.0}}")));
        orbiter(new ActionSpec("wait", Room.object("{\"duration\":1.0}")));
        assertThat(totals().get("metresTravelled")).isCloseTo(0.4, within(1e-9));
    }

    @Test
    void whatItHurtsAndKillsCountsAsTheHpLost() {
        JDBC.update("UPDATE resources SET state = state || ?::jsonb WHERE id = ?",
                "{\"damageable\":true,\"hp\":0.001,\"position\":{\"x\":7.0,\"y\":4.0}}", room.rat);
        for (int each = 0; each < 30 && resourceStore.exists(room.rat); each++) {
            orbiter(Throw.specFor(room.pebbles, room.rat));
            orbiter(new ActionSpec("wait", Room.object("{\"duration\":3.0}")));
        }
        assertThat(resourceStore.exists(room.rat)).isFalse();
        assertThat(totals()).contains(entry("mobsKilled", 1.0));
        assertThat(totals().get("damageDealt")).as("not the whole blow").isCloseTo(0.001, within(1e-4));
        assertThat(totals()).doesNotContainKey("damageTaken");
    }

    @Test
    void whatItThrowsAtNoCreatureIsNoDamageDealt() {
        advance(room.area, room.throwAtPillar(), Room.hitAndBreak(), T0);
        assertThat(totals()).doesNotContainKeys("damageDealt", "mobsKilled");
    }

    @Test
    void anAdvanceThatIsRolledBackCountsNothing() {
        assertThatThrownBy(() -> tx.executeWithoutResult(_ -> {
            orbiter(new ActionSpec("step", Room.object("{\"to\":{\"x\":8.0,\"y\":4.2}}")));
            orbiter(new ActionSpec("wait", Room.object("{\"duration\":1.0}")));
            throw new IllegalStateException("stop");
        })).hasMessage("stop");
        assertThat(totals()).isEmpty();
    }

    @Test
    void anAreaInNoGameCountsNowhere() {
        Room alone = new Room(resourceStore, tx);
        advance(alone.area, alone.throwAtPillar(), Room.hitAndBreak(), T0);
        assertThat(gameAggregates.totals(List.of(alone.area))).isEmpty();
    }

    @Test
    void aStatusIsWrittenWithItsEventAndEventsComeOldestFirst() {
        GameStatuses gameStatuses = new GameStatuses(resourceStore, new GameActivity(JDBC), gameAggregates);
        tx.executeWithoutResult(_ -> resourceStore.update(((Area) resourceStore.get(room.area).orElseThrow())
                .withTime(12.5)));
        tx.executeWithoutResult(_ -> gameAggregates.record(game,
                GameEvent.depth(new Area("Dungeon 2", 0.0), 3.0, T0)));
        Game closed = tx.execute(_ -> gameStatuses.write(gameStatuses.lock(game).orElseThrow()
                .closed(ClosedBecause.ABANDONED, T0.plus(Duration.ofHours(1))), T0.plus(Duration.ofHours(1))));
        assertThat(closed).isEqualTo(resourceStore.get(game).orElseThrow());
        assertThat(gameAggregates.of(game).orElseThrow().events()).containsExactly(
                new GameEvent("depth", new GameEvent.Body(new Area("Dungeon 2", 0.0).depth(), "Dungeon 2", null, null),
                        3.0, T0),
                new GameEvent("status", new GameEvent.Body(null, null, "closed", "abandoned"), 12.5,
                        T0.plus(Duration.ofHours(1))));
        assertThat(gameAggregates.of(ResourceKind.GAME.newId())).isEmpty();
    }
}
