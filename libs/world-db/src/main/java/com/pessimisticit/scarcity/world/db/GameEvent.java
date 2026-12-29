package com.pessimisticit.scarcity.world.db;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Game;
import java.time.Instant;
import java.util.Locale;

/**
 * Something notable that happened in a game (docs/games.md, "Totals and notable events").
 *
 * @param kind what: {@code depth}, {@code bottom} or {@code status}
 * @param body what there is to say of it, by its kind
 * @param time the game time it happened at
 * @param wallTime the wall time it happened at
 */
public record GameEvent(String kind, Body body, double time, Instant wallTime) {

    /** {@code depth} and {@code area}, the area's name, of an area reached; {@code status} and why of a new status. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Body(Integer depth, String area, String status, String closedBecause) {
    }

    /** The first area at a depth no one had reached before is reached. */
    public static GameEvent depth(Area area, double time, Instant wallTime) {
        return new GameEvent("depth", new Body(area.depth(), area.name(), null, null), time, wallTime);
    }

    /** The bottom of a branch is reached. */
    public static GameEvent bottom(Area area, double time, Instant wallTime) {
        return new GameEvent("bottom", new Body(area.depth(), area.name(), null, null), time, wallTime);
    }

    /** {@code game} has the status it now has. */
    static GameEvent status(Game game, double time, Instant wallTime) {
        return new GameEvent("status", new Body(null, null, wire(game.status()),
                game.closedBecause() == null ? null : wire(game.closedBecause())), time, wallTime);
    }

    private static String wire(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }
}
