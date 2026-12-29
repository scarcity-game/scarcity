package com.pessimisticit.scarcity.world.db;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.model.Game;
import java.time.Instant;
import java.util.Optional;

/**
 * The one way a game's status is written (docs/games.md, "Game status"): with the game's row locked, and as a notable
 * event of the game. Joins the caller's transaction and starts none.
 */
public final class GameStatuses {

    private final ResourceStore resourceStore;
    private final GameActivity gameActivity;
    private final GameAggregates gameAggregates;

    public GameStatuses(ResourceStore resourceStore, GameActivity gameActivity, GameAggregates gameAggregates) {
        this.resourceStore = resourceStore;
        this.gameActivity = gameActivity;
        this.gameAggregates = gameAggregates;
    }

    /** {@code gameId}, its row locked ({@link GameActivity#lock}); empty if there is no such game. */
    public Optional<Game> lock(String gameId) {
        return gameActivity.lock(gameId).flatMap(_ -> resourceStore.get(gameId))
                .filter(Game.class::isInstance).map(Game.class::cast);
    }

    /** Stores {@code game}, locked, whose status changed at {@code at}; as it now is. */
    public Game write(Game game, Instant at) {
        long version = resourceStore.update(game).version();
        gameAggregates.record(game.id(), GameEvent.status(game, gameAggregates.time(game.id()), at));
        return game.withVersion(version);
    }
}
