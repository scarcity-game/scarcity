package com.pessimisticit.scarcity.world.play;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Why a walk is over (docs/actions.md, "Going somewhere"). The keys are the client's to put into words. */
enum WalkEnd {
    /** It is there, or as near as was asked with no wall between. */
    @JsonProperty("arrived") ARRIVED,
    /** The player knows no way there. */
    @JsonProperty("no-way") NO_WAY,
    /** Something in the way keeps it from a step, or from getting any nearer. */
    @JsonProperty("blocked") BLOCKED,
    /** The creature isn't in the player's view, not even as it was last seen. */
    @JsonProperty("gone") GONE,
    /** It is where the creature was last seen. */
    @JsonProperty("out-of-sight") OUT_OF_SIGHT,
    /** It has less hp than before the step, or none. */
    @JsonProperty("hurt") HURT,
    /** A mob is in sight that wasn't before the step. */
    @JsonProperty("mob-in-sight") MOB_IN_SIGHT,
    /** The step ended before it was to: something came in the way. */
    @JsonProperty("cut-short") CUT_SHORT,
    /** To a point with a mob in sight, one step is all. */
    @JsonProperty("one-step") ONE_STEP,

    /** Everything it was to collect is, as far as the player knows. */
    @JsonProperty("nothing-left") NOTHING_LEFT
}
