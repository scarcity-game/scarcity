package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.db.AreaRepository;
import com.pessimisticit.scarcity.world.db.GameActivity;
import com.pessimisticit.scarcity.world.db.GameProgress;
import com.pessimisticit.scarcity.world.engine.AdvanceResult;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.GameResult;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.rules.Death;
import java.time.Clock;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Closes a game when its last character dies (docs/games.md, "Game status"; #1508), in the transaction of the
 * advance that killed it: {@code closedBecause: died}, with how it went, its turns deleted and its
 * levels shown whole. Permadeath: nothing reopens it.
 */
@Component
class GameEnd {

    private static final Logger LOG = LoggerFactory.getLogger(GameEnd.class);

    private final ResourceStore resourceStore;
    private final GameActivity gameActivity;
    private final GameProgress gameProgress;
    private final AreaRepository areaRepository;
    private final Clock clock;

    GameEnd(ResourceStore resourceStore, GameActivity gameActivity, GameProgress gameProgress,
            AreaRepository areaRepository, Clock clock) {
        this.resourceStore = resourceStore;
        this.gameActivity = gameActivity;
        this.gameProgress = gameProgress;
        this.areaRepository = areaRepository;
        this.clock = clock;
    }

    /** Closes the game of {@code areaId} if {@code result}, its committed advance, killed the last character in it. */
    void after(String areaId, AdvanceResult result) {
        Optional<Death> last = result.deaths().stream().filter(death -> death.dead() instanceof Player)
                .reduce((_, later) -> later);
        if (last.isEmpty()) {
            return;
        }
        Optional<String> gameId = resourceStore.parentOf(areaId);
        if (gameId.isPresent() && !gameProgress.hasPlayer(gameId.get())) {
            close(gameId.get(), last.get());
        }
    }

    /**
     * The advance already shares the game's row, and now takes it for itself. Two areas of one game doing so at once
     * would wait for each other; with one player per game only one of them can lose its last.
     */
    private void close(String gameId, Death death) {
        gameActivity.lock(gameId);
        Game game = resourceStore.get(gameId).filter(Game.class::isInstance).map(Game.class::cast).orElseThrow();
        GameResult howItWent = GameResult.of((Player) death.dead(), death.killer(), gameProgress.deepest(gameId),
                death.time());
        resourceStore.update(game.died(howItWent, clock.instant()));
        int cleared = areaRepository.end(gameId);
        LOG.info("{}: its last character died at depth {}; {} turns cleared", gameId, howItWent.depth(), cleared);
    }
}
