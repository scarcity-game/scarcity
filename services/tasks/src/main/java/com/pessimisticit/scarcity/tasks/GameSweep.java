package com.pessimisticit.scarcity.tasks;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.db.GameActivity;
import com.pessimisticit.scarcity.world.db.TurnOutbox;
import com.pessimisticit.scarcity.world.model.Game;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Idles and closes the games nobody acts in (docs/resources.md, "Game status"; #503; out of world in #578): each
 * playable game whose status {@link Game#swept} changes is written in a transaction of its own, under its row's
 * lock, its activity read again once the advances holding the game committed. A game it closes has its turns
 * deleted from the turn outbox. The lock and the second read make it agree with world's advances and abandons,
 * and with a sweep still running when the next one starts.
 */
@Component
@Order(1)
class GameSweep implements Task {

    private static final Logger LOG = LoggerFactory.getLogger(GameSweep.class);

    private final ResourceStore resourceStore;
    private final GameActivity gameActivity;
    private final TurnOutbox turnOutbox;
    private final GameSweepProperties gameSweepProperties;
    private final TransactionTemplate tx;
    private final Clock clock;

    GameSweep(ResourceStore resourceStore, GameActivity gameActivity, TurnOutbox turnOutbox,
            GameSweepProperties gameSweepProperties, TransactionTemplate tx, Clock clock) {
        this.resourceStore = resourceStore;
        this.gameActivity = gameActivity;
        this.turnOutbox = turnOutbox;
        this.gameSweepProperties = gameSweepProperties;
        this.tx = tx;
        this.clock = clock;
    }

    @Override
    public String name() {
        return "game sweep";
    }

    /** One sweep of every playable game: how many it changed, and how many it failed on. */
    @Override
    public Outcome run() {
        int changed = 0;
        int failed = 0;
        for (String gameId : gameActivity.playable()) {
            try {
                changed += sweep(gameId) ? 1 : 0;
            } catch (RuntimeException e) {
                failed++;
                LOG.warn("game sweep of {} failed: {}", gameId, e.toString());
            }
        }
        return new Outcome(changed, failed);
    }

    private boolean sweep(String gameId) {
        Instant now = clock.instant();
        Optional<Instant> quiet = gameActivity.lastActive(gameId);
        Optional<Game> game = game(gameId);
        if (quiet.isEmpty() || game.isEmpty() || game.get().swept(quiet.get(), now, idleAfter(), closeAfter())
                == game.get()) {
            return false;
        }
        Boolean written = tx.execute(ignored -> write(gameId, now));
        return Boolean.TRUE.equals(written);
    }

    /** Under the game's lock: its activity and status read again, and the change written if there still is one. */
    private boolean write(String gameId, Instant now) {
        Optional<Instant> lastActive = gameActivity.lock(gameId);
        Optional<Game> game = game(gameId);
        if (lastActive.isEmpty() || game.isEmpty()) {
            return false;
        }
        Game next = game.get().swept(lastActive.get(), now, idleAfter(), closeAfter());
        if (next == game.get()) {
            return false;
        }
        resourceStore.update(next);
        int cleared = next.playable() ? 0 : turnOutbox.clearGame(gameId);
        LOG.info("{}: {} -> {}, last active {}; {} turns cleared", gameId, name(game.get()), name(next),
                lastActive.get(), cleared);
        return true;
    }

    private static String name(Game game) {
        return game.status().name().toLowerCase(Locale.ROOT);
    }

    private Optional<Game> game(String gameId) {
        return resourceStore.get(gameId).filter(Game.class::isInstance).map(Game.class::cast);
    }

    private Duration idleAfter() {
        return gameSweepProperties.idleAfter();
    }

    private Duration closeAfter() {
        return gameSweepProperties.closeAfter();
    }
}
