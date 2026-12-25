package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * What a mob is about, which its intelligence keeps in mind for it from one turn to the next (docs/actions.md,
 * "Memory"). The intelligence writes it; world stores it and sends it back, and no rule reads it. A new intelligence
 * adds the modes and fields it needs, optional ones, so that the minds already stored still read.
 * Keys it doesn't know are ignored, as in {@link Memory}.
 *
 * @param mode what it is doing
 * @param since the game time it has been doing that
 * @param nerve the share of its max hp below which this one flees, drawn once for it; null for one that never drew it
 * @param goal the place it is making for; null for none
 * @param alarmed the game time it last had a foe in sight; null for never
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record Mind(
        @JsonProperty(required = true) Mode mode,
        @JsonProperty(required = true) double since,
        Double nerve,
        Position goal,
        Double alarmed) {

    /** What a mob may be doing. */
    public enum Mode {
        /** After a quarry, or looking for one. */
        @JsonProperty("hunt") HUNT,
        /** Near its quarry, holding back for the rest of its pack. */
        @JsonProperty("gather") GATHER,
        /** Done holding back: it goes in, whoever is with it, until its quarry is out of sight. */
        @JsonProperty("pounce") POUNCE,
        /** Badly hurt: out of its foes' sight until it has healed. */
        @JsonProperty("flee") FLEE
    }

    public Mind {
        Check.required(mode, "mode");
        Check.nonNegative(since, "since");
        if (nerve != null) {
            Check.nonNegative(nerve, "nerve");
        }
        Check.optionalNonNegative(alarmed, "alarmed");
    }

    /** One that never had a foe in sight. */
    public Mind(Mode mode, double since, Double nerve, Position goal) {
        this(mode, since, nerve, goal, null);
    }

    /** The mind now: {@code newMode} from {@code time} on, or since when it was if it is the same; and no goal. */
    public Mind in(Mode newMode, double time) {
        return new Mind(newMode, newMode == mode ? since : time, nerve, null, alarmed);
    }

    /** The same, making for {@code newGoal}; null: for nowhere. */
    public Mind toward(Position newGoal) {
        return new Mind(mode, since, nerve, newGoal, alarmed);
    }

    /** The same, with a foe in sight at game time {@code time}. */
    public Mind alarmedAt(double time) {
        return new Mind(mode, since, nerve, goal, time);
    }
}
