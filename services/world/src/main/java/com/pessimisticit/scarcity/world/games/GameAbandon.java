package com.pessimisticit.scarcity.world.games;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.db.GameActivity;
import com.pessimisticit.scarcity.world.db.TurnOutbox;
import com.pessimisticit.scarcity.world.model.ClosedBecause;
import com.pessimisticit.scarcity.world.model.Game;
import java.time.Clock;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Its owner gives a game up (docs/resources.md, "Game status"; #572): under the game row's lock, as any status
 * change, the game is {@code closed} ({@code closedBecause: abandoned}) and its turns are deleted from the turn
 * outbox, in one transaction.
 */
@Component
class GameAbandon {

    private static final Logger LOG = LoggerFactory.getLogger(GameAbandon.class);

    /** Why a game wasn't abandoned, each with the status {@link GameController} answers. */
    enum Refusal {
        /** 404. */
        UNKNOWN,
        /** 403: the caller isn't the game's owner. */
        NOT_OWNER,
        /** 409: it is already closed or archived. */
        NOT_PLAYABLE
    }

    /** A refused abandon; nothing was written. */
    static final class Refused extends RuntimeException {

        private static final long serialVersionUID = 1L;

        private final Refusal refusal;

        Refused(Refusal refusal, String message) {
            super(message);
            this.refusal = refusal;
        }

        Refusal refusal() {
            return refusal;
        }
    }

    private final ResourceStore resourceStore;
    private final GameActivity gameActivity;
    private final TurnOutbox turnOutbox;
    private final TransactionTemplate tx;
    private final Clock clock;

    GameAbandon(ResourceStore resourceStore, GameActivity gameActivity, TurnOutbox turnOutbox, TransactionTemplate tx,
            Clock clock) {
        this.resourceStore = resourceStore;
        this.gameActivity = gameActivity;
        this.turnOutbox = turnOutbox;
        this.tx = tx;
        this.clock = clock;
    }

    /**
     * Closes {@code gameId} for the user {@code sub}, its owner.
     *
     * @return the closed game
     * @throws Refused if it is unknown, not {@code sub}'s, or not playable
     */
    Game abandon(String gameId, String sub) {
        return tx.execute(entry -> {
            Optional<Game> game = gameActivity.lock(gameId).flatMap(last -> resourceStore.get(gameId))
                    .filter(Game.class::isInstance).map(Game.class::cast);
            if (game.isEmpty()) {
                throw new Refused(Refusal.UNKNOWN, "unknown game " + gameId);
            }
            if (!game.get().ownedBy(sub)) {
                throw new Refused(Refusal.NOT_OWNER, "only the game's owner may abandon it");
            }
            if (!game.get().playable()) {
                throw new Refused(Refusal.NOT_PLAYABLE, gameId + " is already over");
            }
            Game closed = game.get().closed(ClosedBecause.ABANDONED, clock.instant());
            long version = resourceStore.update(closed).version();
            int cleared = turnOutbox.clearGame(gameId);
            LOG.info("{}: abandoned by its owner; {} turns cleared", gameId, cleared);
            return closed.withVersion(version);
        });
    }
}
