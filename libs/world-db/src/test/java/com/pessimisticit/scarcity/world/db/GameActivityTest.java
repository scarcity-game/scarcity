package com.pessimisticit.scarcity.world.db;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.ClosedBecause;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.Turn;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

/** When someone last acted in a game, and its row's locks (docs/resources.md, "Game status"; #503). */
class GameActivityTest extends DbTest {

    private final GameActivity gameActivity = new GameActivity(JDBC);

    private record Made(String game, String first, String second, Instant createdAt) {
    }

    private Made game() {
        String game = Ids.newId(ResourceKind.GAME);
        String first = Ids.newId(ResourceKind.AREA);
        String second = Ids.newId(ResourceKind.AREA);
        tx.executeWithoutResult(transaction -> {
            resourceStore.create(new Game("g").withId(game), null);
            resourceStore.create(new Area("one", 0.0).withId(first), game);
            resourceStore.create(new Area("two", 0.0).withId(second), game);
            areaLock.begin(first, T0);
            areaLock.begin(second, T0);
        });
        Instant createdAt = JDBC.queryForObject("SELECT created_at FROM resources WHERE id = ?", Timestamp.class, game)
                .toInstant();
        return new Made(game, first, second, createdAt);
    }

    @Test
    void aGameNobodyActedInWasLastActiveWhenItWasMade() {
        Made made = game();
        assertThat(lock(made.game())).contains(made.createdAt());
    }

    @Test
    void aGameWasLastActiveAtTheLatestTouchOfAnyOfItsAreas() {
        Made made = game();
        Instant later = made.createdAt().plusSeconds(60);
        tx.executeWithoutResult(transaction -> {
            gameActivity.touch(made.first(), later.plusSeconds(30));
            gameActivity.touch(made.second(), later);
        });
        assertThat(lock(made.game())).contains(later.plusSeconds(30));
    }

    @Test
    void anUnknownGameHasNoActivity() {
        assertThat(lock(Ids.newId(ResourceKind.GAME))).isEmpty();
    }

    @Test
    void onlyOpenAndIdleGamesArePlayable() {
        Made open = game();
        Made closed = game();
        tx.executeWithoutResult(transaction -> resourceStore.update(((Game) resourceStore.get(closed.game()).orElseThrow())
                .closed(ClosedBecause.ABANDONED, T0)));
        assertThat(gameActivity.playable()).contains(open.game()).doesNotContain(closed.game());
    }

    @Test
    void clearingAGameDeletesTheTurnsOfItsAreasOnly() {
        Made made = game();
        Made other = game();
        TurnOutbox outbox = new TurnOutbox(JDBC, "microbe"::equals, () -> { });
        tx.executeWithoutResult(transaction -> {
            for (String area : new String[] {made.first(), made.second(), other.first()}) {
                outbox.offer(area, new Area("a", 1.0).withQueue(List.of(
                        new Turn(Ids.newId(ResourceKind.ENTITY), new Controller.Service("microbe"), 1.0))));
            }
        });
        Integer cleared = tx.execute(transaction -> outbox.clearGame(made.game()));
        assertThat(cleared).isEqualTo(2);
        assertThat(JDBC.queryForObject("SELECT count(*) FROM turn_outbox WHERE area_id = ?", Integer.class,
                other.first())).isEqualTo(1);
    }

    @Test
    void aStatusChangeWaitsForTheAdvancesThatHoldTheGame() throws Exception {
        Made made = game();
        CountDownLatch shared = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Thread advance = Thread.ofPlatform().start(() -> tx.executeWithoutResult(transaction -> {
            gameActivity.share(made.game());
            shared.countDown();
            await(release);
            gameActivity.touch(made.first(), made.createdAt().plusSeconds(5));
        }));
        await(shared);
        AtomicLong lockedAt = new AtomicLong();
        Thread sweep = Thread.ofPlatform().start(() -> tx.executeWithoutResult(transaction -> {
            Optional<Instant> last = gameActivity.lock(made.game());
            lockedAt.set(System.nanoTime());
            assertThat(last).contains(made.createdAt().plusSeconds(5));
        }));
        Thread.sleep(200);
        assertThat(lockedAt).hasValue(0);
        release.countDown();
        advance.join(10_000);
        sweep.join(10_000);
        assertThat(lockedAt.get()).isPositive();
    }

    @Test
    void advancesSharingTheGameDontWaitForEachOther() throws Exception {
        Made made = game();
        CountDownLatch first = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(1);
        Thread holder = Thread.ofPlatform().start(() -> tx.executeWithoutResult(transaction -> {
            gameActivity.share(made.game());
            first.countDown();
            await(done);
        }));
        await(first);
        tx.executeWithoutResult(transaction -> gameActivity.share(made.game()));
        done.countDown();
        holder.join(10_000);
    }

    private Optional<Instant> lock(String game) {
        Optional<Instant> last = tx.execute(transaction -> gameActivity.lock(game));
        return last;
    }

    private static void await(CountDownLatch latch) {
        try {
            assertThat(latch.await(10, TimeUnit.SECONDS)).isTrue();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
