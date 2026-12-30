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
 * @param awake the game time of its first turn since it was made or last slept; null for one that has had none
 * @param left where it set out from on its last step toward a noise, not to go straight back; null for any other step
 * @param stuck the most hp it has had since it lost the way to its foe; null while it has one, or no foe
 * @param provoked the game time it last had in sight whom it was confronted by; null while nobody bothers it
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record Mind(
        @JsonProperty(required = true) Mode mode,
        @JsonProperty(required = true) double since,
        Double nerve,
        Position goal,
        Double alarmed,
        Double awake,
        Position left,
        Double stuck,
        Double provoked) {

    /** What a mob may be doing. */
    public enum Mode {
        /** After a quarry, or looking for one. */
        @JsonProperty("hunt") HUNT,
        /** Near its quarry, holding back for the rest of its pack. */
        @JsonProperty("gather") GATHER,
        /** Done holding back: it goes in, whoever is with it, until its quarry is out of sight. */
        @JsonProperty("pounce") POUNCE,
        /** Out of its foes' sight: hurt, until healed; hurt by one it can't get at; or timid and provoked. */
        @JsonProperty("flee") FLEE
    }

    public Mind {
        Check.of("mode").required(mode);
        Check.of("since").nonNegative(since);
        if (nerve != null) {
            Check.of("nerve").nonNegative(nerve);
        }
        Check.of("alarmed").optionalNonNegative(alarmed);
        Check.of("awake").optionalNonNegative(awake);
        Check.of("stuck").optionalNonNegative(stuck);
        Check.of("provoked").optionalNonNegative(provoked);
    }

    /** One that never had a foe in sight. */
    public Mind(Mode mode, double since, Double nerve, Position goal) {
        this(mode, since, nerve, goal, null, null, null, null, null);
    }

    /**
     * The mind now: {@code newMode} from {@code time} on, or since when it was if it is the same; and no goal, nor
     * anywhere it left.
     */
    public Mind in(Mode newMode, double time) {
        return new Mind(newMode, newMode == mode ? since : time, nerve, null, alarmed, awake, null, stuck, provoked);
    }

    /** The same, making for {@code newGoal}; null: for nowhere. */
    public Mind toward(Position newGoal) {
        return new Mind(mode, since, nerve, newGoal, alarmed, awake, left, stuck, provoked);
    }

    /** The same, on its way toward a noise from {@code place}; null: on no such way. */
    public Mind leaving(Position place) {
        return new Mind(mode, since, nerve, goal, alarmed, awake, place, stuck, provoked);
    }

    /** The same, with a foe in sight at game time {@code time}. */
    public Mind alarmedAt(double time) {
        return new Mind(mode, since, nerve, goal, time, awake, left, stuck, provoked);
    }

    /** The same, awake since game time {@code time}; null: asleep. */
    public Mind awakeSince(Double time) {
        return new Mind(mode, since, nerve, goal, alarmed, time, left, stuck, provoked);
    }

    /** The same, with {@code newNerve}. */
    public Mind withNerve(double newNerve) {
        return new Mind(mode, since, newNerve, goal, alarmed, awake, left, stuck, provoked);
    }

    /** The same, cut off from its foe and with at most {@code hp} since; null: not cut off. */
    public Mind stuckAt(Double hp) {
        return new Mind(mode, since, nerve, goal, alarmed, awake, left, hp, provoked);
    }

    /** The same, provoked at game time {@code time}; null: calm. */
    public Mind provokedAt(Double time) {
        return new Mind(mode, since, nerve, goal, alarmed, awake, left, stuck, time);
    }
}
