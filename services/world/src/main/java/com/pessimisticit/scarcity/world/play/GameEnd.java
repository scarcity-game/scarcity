package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.db.AreaRepository;
import com.pessimisticit.scarcity.world.db.GameActivity;
import com.pessimisticit.scarcity.world.db.GameProgress;
import com.pessimisticit.scarcity.world.engine.AdvanceResult;
import com.pessimisticit.scarcity.world.engine.Write;
import com.pessimisticit.scarcity.world.model.ClosedBecause;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.GameResult;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.item.Prize;
import com.pessimisticit.scarcity.world.model.rules.Death;
import java.time.Clock;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Closes a game when a player picks up its prize, or its last character dies (docs/games.md, "Game status"; #1508,
 * #1644), in the transaction of the advance in which it did: {@code closedBecause: won} or {@code died}, with how it
 * went, its turns deleted and its levels shown whole. Nothing reopens it.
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

    /**
     * Closes the game of {@code areaId} if in {@code result}, its committed advance, a player picked up a prize, or the
     * last character in it died.
     */
    void after(String areaId, AdvanceResult result) {
        Optional<Player> winner = result.writes().stream()
                .filter(write -> write.op() == Write.Op.CREATED && write.resource() instanceof Prize)
                .flatMap(write -> resourceStore.get(write.parent()).stream())
                .filter(Player.class::isInstance).map(Player.class::cast).findFirst();
        if (winner.isPresent()) {
            String game = resourceStore.parentOf(areaId).orElseThrow();
            close(game, ClosedBecause.WON,
                    GameResult.of(winner.get(), null, gameProgress.deepest(game), result.area().time()));
            return;
        }
        Optional<Death> last = result.deaths().stream().filter(death -> death.dead() instanceof Player)
                .reduce((_, later) -> later);
        if (last.isEmpty()) {
            return;
        }
        Optional<String> gameId = resourceStore.parentOf(areaId);
        if (gameId.isPresent() && !gameProgress.hasPlayer(gameId.get())) {
            Death death = last.get();
            close(gameId.get(), ClosedBecause.DIED, GameResult.of((Player) death.dead(), death.killer(),
                    gameProgress.deepest(gameId.get()), death.time()));
        }
    }

    /**
     * The advance already shares the game's row, and now takes it for itself. Two areas of one game doing so at once
     * would wait for each other; with one player per game only one of them can lose its last.
     */
    private void close(String gameId, ClosedBecause because, GameResult howItWent) {
        gameActivity.lock(gameId);
        Game game = resourceStore.get(gameId).filter(Game.class::isInstance).map(Game.class::cast).orElseThrow();
        resourceStore.update(because == ClosedBecause.WON ? game.won(howItWent, clock.instant())
                : game.died(howItWent, clock.instant()));
        int cleared = areaRepository.end(gameId);
        LOG.info("{}: {} at depth {}; {} turns cleared", gameId, because, howItWent.depth(), cleared);
    }
}
