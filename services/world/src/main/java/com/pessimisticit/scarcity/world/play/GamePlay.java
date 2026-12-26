package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.observability.Spans;
import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.db.GameActivity;
import com.pessimisticit.scarcity.world.engine.IntentRejected;
import com.pessimisticit.scarcity.world.intelligence.IntelligenceProperties;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Game;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * What an advance asks of its area's game (docs/games.md, "Game status"; #503), in the advance's
 * transaction: whether it can be played, and that someone acted in it.
 */
@Component
class GamePlay {

    private final ResourceStore resourceStore;
    private final GameActivity gameActivity;
    private final IntelligenceProperties intelligenceProperties;
    private final Spans spans;

    GamePlay(ResourceStore resourceStore, GameActivity gameActivity, IntelligenceProperties intelligenceProperties,
            Spans spans) {
        this.resourceStore = resourceStore;
        this.gameActivity = gameActivity;
        this.intelligenceProperties = intelligenceProperties;
        this.spans = spans;
    }

    /**
     * Holds the area's game against a status change for the rest of the transaction, then rejects the intent if
     * the game is closed or archived. An area in no game is always played.
     *
     * @throws IntentRejected {@code GAME_CLOSED}
     */
    void requirePlayable(String areaId) {
        Optional<String> gameId = resourceStore.parentOf(areaId);
        if (gameId.isEmpty()) {
            return;
        }
        gameActivity.share(gameId.get());
        Optional<Game> game = resourceStore.get(gameId.get()).filter(Game.class::isInstance).map(Game.class::cast);
        if (game.isPresent() && !game.get().playable()) {
            throw new IntentRejected(IntentRejected.Reason.GAME_CLOSED, gameId.get() + " is "
                    + game.get().status().name().toLowerCase(Locale.ROOT) + ": it can be spectated, not played");
        }
    }

    /**
     * {@code caller}'s intent advanced {@code areaId} at {@code at}: someone acted in the game, unless an
     * intelligence service did, as it plays the game's creatures, not its characters. The caller holds the area's
     * lock. A {@code world.game.acted} span.
     */
    void acted(String areaId, Controller caller, Instant at) {
        spans.in("world.game.acted", () -> {
            if (!(caller instanceof Controller.Service service
                    && intelligenceProperties.registered(service.principal()))) {
                gameActivity.touch(areaId, at);
            }
        });
    }
}
