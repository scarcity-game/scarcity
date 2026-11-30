package com.pessimisticit.scarcity.world;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.db.GameActivity;
import com.pessimisticit.scarcity.world.db.TurnOutbox;
import com.pessimisticit.scarcity.world.model.Game;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Idles and closes the games nobody acts in (docs/resources.md, "Game status"; #503), every
 * {@link GameSweepProperties#every()}: each playable game whose status {@link Game#swept} changes is written in a
 * transaction of its own, under its row's lock, its activity read again once the advances holding the game
 * committed. A game it closes has its turns deleted from the turn outbox. Every world pod sweeps; the lock and the
 * second read make two sweeps of one game agree.
 */
@Component
class GameSweep implements SmartLifecycle {

    private static final Logger LOG = LoggerFactory.getLogger(GameSweep.class);

    private final ResourceStore resourceStore;
    private final GameActivity gameActivity;
    private final TurnOutbox turnOutbox;
    private final GameSweepProperties gameSweepProperties;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final MeterRegistry meters;
    private ScheduledExecutorService scheduler;
    private volatile boolean running;

    GameSweep(ResourceStore resourceStore, GameActivity gameActivity, TurnOutbox turnOutbox,
            GameSweepProperties gameSweepProperties, TransactionTemplate tx, Clock clock, MeterRegistry meters) {
        this.resourceStore = resourceStore;
        this.gameActivity = gameActivity;
        this.turnOutbox = turnOutbox;
        this.gameSweepProperties = gameSweepProperties;
        this.tx = tx;
        this.clock = clock;
        this.meters = meters;
    }

    @Override
    public void start() {
        scheduler = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().name("game-sweep").factory());
        running = true;
        long every = gameSweepProperties.every().toMillis();
        scheduler.scheduleWithFixedDelay(this::run, every, every, TimeUnit.MILLISECONDS);
    }

    @Override
    public void stop() {
        running = false;
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    private void run() {
        try {
            sweep();
        } catch (RuntimeException e) {
            LOG.warn("game sweep failed: {}", e.toString());
        }
    }

    /** One sweep of every playable game; how many it changed. */
    int sweep() {
        int changed = 0;
        for (String gameId : gameActivity.playable()) {
            try {
                changed += sweep(gameId) ? 1 : 0;
            } catch (RuntimeException e) {
                LOG.warn("game sweep of {} failed: {}", gameId, e.toString());
            }
        }
        return changed;
    }

    private boolean sweep(String gameId) {
        Instant now = clock.instant();
        Optional<Instant> quiet = gameActivity.lastActive(gameId);
        Optional<Game> game = game(gameId);
        if (quiet.isEmpty() || game.isEmpty() || game.get().swept(quiet.get(), now, idleAfter(), closeAfter())
                == game.get()) {
            return false;
        }
        Boolean written = tx.execute(s -> write(gameId, now));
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
        String status = next.status().name().toLowerCase(Locale.ROOT);
        LOG.info("{}: {} -> {}, last active {}; {} turns cleared", gameId,
                game.get().status().name().toLowerCase(Locale.ROOT), status, lastActive.get(), cleared);
        Counter.builder("world.games.swept").description("game status changes made by the sweep")
                .tag("status", status).register(meters).increment();
        return true;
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
