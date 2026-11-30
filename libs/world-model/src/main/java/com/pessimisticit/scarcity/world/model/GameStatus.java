package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Duration;

/**
 * A game's {@code status} (docs/resources.md, "Game status"; #503). Each status says whether the game
 * can be played and what the sweep makes of it after {@code quiet}, the wall time since anyone last
 * acted in it.
 */
public enum GameStatus {
    /** Someone is in the game: it can be played and spectated. */
    @JsonProperty("open") OPEN {
        @Override
        GameStatus swept(Duration quiet, Duration idleAfter, Duration closeAfter) {
            if (quiet.compareTo(closeAfter) >= 0) {
                return CLOSED;
            }
            return quiet.compareTo(idleAfter) >= 0 ? IDLE : this;
        }
    },
    /** Open, but nobody has acted for {@code idleAfter}: it can still be played. */
    @JsonProperty("idle") IDLE {
        @Override
        GameStatus swept(Duration quiet, Duration idleAfter, Duration closeAfter) {
            if (quiet.compareTo(closeAfter) >= 0) {
                return CLOSED;
            }
            return quiet.compareTo(idleAfter) < 0 ? OPEN : this;
        }
    },
    /** Over: it can be spectated, not played. */
    @JsonProperty("closed") CLOSED,
    /** Closed for longer than the grace period: its areas are gone (#505), only the game remains. */
    @JsonProperty("archived") ARCHIVED;

    /** Whether intents are taken in a game of this status. */
    public boolean playable() {
        return this == OPEN || this == IDLE;
    }

    /** The status the sweep gives a game of this status that has been quiet for {@code quiet}; the same: no change. */
    GameStatus swept(Duration quiet, Duration idleAfter, Duration closeAfter) {
        return this;
    }
}
