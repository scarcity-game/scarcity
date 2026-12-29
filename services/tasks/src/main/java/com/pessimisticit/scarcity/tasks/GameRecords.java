package com.pessimisticit.scarcity.tasks;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.db.GameActivity;
import com.pessimisticit.scarcity.world.db.GameStatuses;
import com.pessimisticit.scarcity.world.model.Game;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** The games as the tasks see them: each one's row, which a task locks before it writes, and its resource. */
@Component
class GameRecords {

    private final ResourceStore resourceStore;
    private final GameActivity gameActivity;
    private final GameStatuses gameStatuses;

    GameRecords(ResourceStore resourceStore, GameActivity gameActivity, GameStatuses gameStatuses) {
        this.resourceStore = resourceStore;
        this.gameActivity = gameActivity;
        this.gameStatuses = gameStatuses;
    }

    /** The ids of the games that can be played. */
    List<String> playable() {
        return gameActivity.playable();
    }

    /** When the game was last acted in; empty if there is no such game. */
    Optional<Instant> lastActive(String gameId) {
        return gameActivity.lastActive(gameId);
    }

    /** As {@link #lastActive}, locking the game's row for the rest of the transaction. */
    Optional<Instant> lock(String gameId) {
        return gameActivity.lock(gameId);
    }

    Optional<Game> game(String gameId) {
        return resourceStore.get(gameId).filter(Game.class::isInstance).map(Game.class::cast);
    }

    /** Writes {@code game}, locked, whose status changed at {@code now}. */
    void update(Game game, Instant now) {
        gameStatuses.write(game, now);
    }
}
