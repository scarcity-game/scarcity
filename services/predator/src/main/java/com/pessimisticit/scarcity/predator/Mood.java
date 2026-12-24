package com.pessimisticit.scarcity.predator;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Position;

/**
 * What the predator keeps in mind for a beast from turn to turn (docs/actions.md, "Memory").
 *
 * @param mode what it is about
 * @param since the game time it has been about that
 * @param nerve the share of its max hp below which this beast flees, drawn once
 * @param goal where it is running to hide; null when it isn't
 */
record Mood(
        @JsonProperty(required = true) Mode mode,
        @JsonProperty(required = true) double since,
        @JsonProperty(required = true) double nerve,
        Position goal) {

    /** What a beast is about. */
    enum Mode {
        /** After a quarry, or looking for one. */
        @JsonProperty("hunt") HUNT,
        /** Near its quarry, holding back for the rest of the pack. */
        @JsonProperty("gather") GATHER,
        /** Done holding back: it goes in, whoever is with it, until its quarry is out of sight. */
        @JsonProperty("pounce") POUNCE,
        /** Badly hurt: out of its foes' sight until it has healed. */
        @JsonProperty("flee") FLEE
    }

    /** The mood now: {@code newMode} from {@code time} on, or the same since when it was. */
    Mood in(Mode newMode, double time) {
        return new Mood(newMode, newMode == mode ? since : time, nerve, null);
    }

    Mood toward(Position newGoal) {
        return new Mood(mode, since, nerve, newGoal);
    }
}
