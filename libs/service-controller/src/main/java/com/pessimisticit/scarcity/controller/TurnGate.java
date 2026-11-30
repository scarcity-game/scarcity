package com.pessimisticit.scarcity.controller;

import java.util.Optional;

/**
 * Optional bean: whether {@link Player} plays a turn at all. A turn the gate rests posts nothing; the entity stays
 * up, so its area waits (game time passes only when someone acts) until another controller, or the game's end,
 * moves things on. Without one every turn is played. Called on {@link Turns}' thread, once per turn played.
 */
@FunctionalInterface
public interface TurnGate {

    /** Why {@code turn} is not played; empty: it is. */
    Optional<String> rest(TurnFrame turn);
}
