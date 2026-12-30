package com.pessimisticit.scarcity.world.db;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.resourcemodel.Page;
import com.pessimisticit.scarcity.world.model.ClosedBecause;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.GameResult;
import com.pessimisticit.scarcity.world.model.Owner;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.time.Instant;
import java.util.List;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The high scores' query (docs/games.md, "High scores"; #1626). */
class GameScoresTest extends DbTest {

    private static final Owner ALICE = new Owner("00000000-0000-4000-8000-0000000000aa", "alice");

    private final GameScores gameScores = new GameScores(JDBC);

    /** The other tests share the database, and make no descents. */
    @BeforeEach
    void noDescents() {
        JDBC.update("DELETE FROM resources WHERE type = 'game' AND state->>'name' = 'Descent'");
    }

    private String made(String name, UnaryOperator<Game> ended) {
        String id = ResourceKind.GAME.newId();
        tx.executeWithoutResult(_ ->
                resourceStore.create(ended.apply(new Game(name).withOwner(ALICE).withId(id)), null));
        return id;
    }

    private static GameResult result(int depth, double level, int kills, double time) {
        return new GameResult("Alia", "human", "fighter", "adventurer", depth, level, kills,
                new GameResult.Killer("goblin", "goblin"), time);
    }

    private String died(int depth, double level, int kills, double time) {
        return made("Descent", game -> game.died(result(depth, level, kills, time), T0));
    }

    private List<String> order() {
        return games(gameScores.best(0, 50));
    }

    private static List<String> games(Page<GameScores.Score> page) {
        return page.items().stream().map(GameScores.Score::game).toList();
    }

    @Test
    void theDeepestComesFirstThenTheLevelTheKillsAndTheShorterTime() {
        String slower = died(9, 2.5, 7, 100.5);
        String faster = died(9, 2.5, 7, 100.25);
        String fewerKills = died(9, 2.5, 6, 1.0);
        String lowerLevel = died(9, 2.25, 99, 1.0);
        String deepest = died(10, 1.0, 0, 9999.0);
        String shallow = died(2, 12.0, 100, 1.0);
        assertThat(order()).containsExactly(deepest, faster, slower, fewerKills, lowerLevel, shallow);
    }

    @Test
    void aWinComesBeforeEveryDeathAlsoOnceArchived() {
        String deeper = died(20, 30.0, 900, 1.0);
        String won = made("Descent", game -> game.won(result(16, 12.0, 100, 50.0), T0).archived());
        String faster = made("Descent", game -> game.won(result(16, 12.0, 100, 40.0), T0));
        assertThat(order()).containsExactly(faster, won, deeper);
        assertThat(gameScores.best(0, 50).items()).extracting(GameScores.Score::won)
                .containsExactly(true, true, false);
    }

    @Test
    void levelsAreComparedExactly() {
        String lower = died(3, 2.6100000000000003, 50, 1.0);
        String higher = died(3, 2.6100000000000008, 1, 2.0);
        assertThat(order()).containsExactly(higher, lower);
    }

    @Test
    void equalScoresStandInTheOrderTheyWereMadeOnEveryPage() {
        List<String> made = List.of(died(1, 1.5, 2, 60.0), died(1, 1.5, 2, 60.0), died(1, 1.5, 2, 60.0));
        assertThat(order()).isEqualTo(made);
        assertThat(games(gameScores.best(0, 2))).isEqualTo(made.subList(0, 2));
        Page<GameScores.Score> last = gameScores.best(1, 2);
        assertThat(games(last)).isEqualTo(made.subList(2, 3));
        assertThat(last.total()).isEqualTo(3);
        assertThat(gameScores.best(2, 2).items()).isEmpty();
    }

    @Test
    void onlyDescentsThatADeathEndedCount() {
        made("Descent", game -> game);
        made("Descent", game -> game.closed(ClosedBecause.ABANDONED, T0));
        made("Descent", game -> game.closed(ClosedBecause.IDLE, T0).archived());
        made("Dive game", game -> game.died(result(5, 5.0, 5, 5.0), T0));
        Page<GameScores.Score> none = gameScores.best(0, 50);
        assertThat(none.items()).isEmpty();
        assertThat(none.total()).isZero();
    }

    @Test
    void anArchivedDescentKeepsItsScoreAndWhenItsCharacterDied() {
        Instant diedAt = T0.plusMillis(123);
        String archived = made("Descent", game -> game.died(result(4, 3.75, 8, 1234.5678), diedAt).archived());
        assertThat(gameScores.best(0, 50).items())
                .containsExactly(new GameScores.Score(archived, ALICE, result(4, 3.75, 8, 1234.5678), false, diedAt));
    }
}
