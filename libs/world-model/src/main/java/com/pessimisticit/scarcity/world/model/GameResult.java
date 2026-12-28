package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * How a game that its character won, or whose death ended it, went (docs/games.md, "Game status"; #1508).
 *
 * @param character the character's name
 * @param race its race's name
 * @param characterClass its class's name; null when it wasn't made by character generation
 * @param background its background's name; null the same way
 * @param depth the deepest area it reached, 0 the first
 * @param level its level, a float
 * @param kills how many its actions killed
 * @param killedBy what killed it; null when that was gone, or itself, and when it won
 * @param time the game time it won or died at
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record GameResult(
        @JsonProperty(required = true) String character,
        @JsonProperty(required = true) String race,
        String characterClass,
        String background,
        @JsonProperty(required = true) int depth,
        @JsonProperty(required = true) double level,
        @JsonProperty(required = true) int kills,
        Killer killedBy,
        @JsonProperty(required = true) double time) {

    /** What killed a character: its {@code prototype} and {@code name}. */
    public record Killer(@JsonProperty(required = true) String prototype, @JsonProperty(required = true) String name) {
        public Killer {
            Check.of("killedBy.prototype").text(prototype);
            Check.of("killedBy.name").text(name);
        }
    }

    public GameResult {
        Check.of("result.character").text(character);
        Check.of("result.race").text(race);
    }

    /**
     * The result of {@code player}'s win or death at {@code time}, killed by {@code killer} (null: nobody),
     * {@code depth} deep.
     */
    public static GameResult of(Player player, Entity killer, int depth, double time) {
        return new GameResult(player.name(), player.prototype(), player.characterClass(), player.background(), depth,
                player.attributes() == null ? 1.0 : player.attributes().level(), player.kills(),
                killer == null ? null : new Killer(killer.prototype(), killer.name()), time);
    }
}
