package com.pessimisticit.scarcity.tasks;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.db.GameActivity;
import com.pessimisticit.scarcity.world.db.GameArchive;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.GameStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Archives the games closed for longer than their grace and deletes their areas (docs/resources.md, "Game status";
 * #505), after the sweep. A game is archived first, in a transaction of its own under its row's lock, so it says
 * what is happening to it; then its areas are deleted one per transaction, oldest first, until the run's budget is
 * spent. An archived game that still has areas is carried on with by the next run, so a run cut short loses nothing.
 * The game row stays, a tombstone, with no children.
 *
 * <p>Nothing else writes an archived game's areas: it takes no intents, and its turns went when it closed.
 */
@Component
@Order(2)
class GameArchiver implements Task {

    private static final Logger LOG = LoggerFactory.getLogger(GameArchiver.class);

    private final ResourceStore resourceStore;
    private final GameActivity gameActivity;
    private final GameArchive gameArchive;
    private final GameArchiveProperties gameArchiveProperties;
    private final TransactionTemplate tx;
    private final Clock clock;

    GameArchiver(ResourceStore resourceStore, GameActivity gameActivity, GameArchive gameArchive,
            GameArchiveProperties gameArchiveProperties, TransactionTemplate tx, Clock clock) {
        this.resourceStore = resourceStore;
        this.gameActivity = gameActivity;
        this.gameArchive = gameArchive;
        this.gameArchiveProperties = gameArchiveProperties;
        this.tx = tx;
        this.clock = clock;
    }

    @Override
    public String name() {
        return "game archiver";
    }

    /** Archives the games due, then deletes archived games' areas within the budget. */
    @Override
    public Outcome run() {
        Instant now = clock.instant();
        Outcome archived = archiveDue(now);
        Outcome deleted = deleteAreas(now.plus(gameArchiveProperties.budget()));
        return new Outcome(archived.changed() + deleted.changed(), archived.failed() + deleted.failed());
    }

    private Outcome archiveDue(Instant now) {
        int changed = 0;
        int failed = 0;
        for (String gameId : gameArchive.closedBefore(now.minus(gameArchiveProperties.unplayedGrace()))) {
            try {
                changed += Boolean.TRUE.equals(tx.execute(ignored -> archive(gameId, now))) ? 1 : 0;
            } catch (RuntimeException e) {
                failed++;
                LOG.warn("archiving {} failed: {}", gameId, e.toString());
            }
        }
        return new Outcome(changed, failed);
    }

    /** Under the game's lock: archived if it is still closed and its grace is over. */
    private boolean archive(String gameId, Instant now) {
        if (gameActivity.lock(gameId).isEmpty()) {
            return false;
        }
        Optional<Game> game = game(gameId);
        if (game.isEmpty() || game.get().status() != GameStatus.CLOSED || game.get().statusAt() == null) {
            return false;
        }
        boolean played = gameArchive.played(gameId);
        Duration grace = played ? gameArchiveProperties.grace() : gameArchiveProperties.unplayedGrace();
        if (game.get().statusAt().plus(grace).isAfter(now)) {
            return false;
        }
        resourceStore.update(game.get().archived(now));
        LOG.info("{}: archived, closed {} ({}), {}", gameId, game.get().statusAt(), game.get().closedBecause(),
                played ? "played" : "unplayed");
        return true;
    }

    private Outcome deleteAreas(Instant deadline) {
        int changed = 0;
        int failed = 0;
        for (String gameId : gameArchive.archivedWithAreas()) {
            List<String> areas = gameArchive.areas(gameId);
            int before = changed;
            for (String areaId : areas) {
                if (!clock.instant().isBefore(deadline)) {
                    LOG.info("budget spent: the next run carries on deleting");
                    return new Outcome(changed, failed);
                }
                try {
                    Integer rows = tx.execute(ignored -> gameArchive.delete(gameId, areaId));
                    changed++;
                    LOG.debug("{}: deleted {}, {} resources", gameId, areaId, rows);
                } catch (RuntimeException e) {
                    failed++;
                    LOG.warn("deleting {} of {} failed: {}", areaId, gameId, e.toString());
                    break;
                }
            }
            if (changed - before == areas.size()) {
                LOG.info("{}: its {} areas deleted", gameId, areas.size());
            }
        }
        return new Outcome(changed, failed);
    }

    private Optional<Game> game(String gameId) {
        return resourceStore.get(gameId).filter(Game.class::isInstance).map(Game.class::cast);
    }
}
