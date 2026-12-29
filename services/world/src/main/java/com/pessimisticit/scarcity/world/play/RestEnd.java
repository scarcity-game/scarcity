package com.pessimisticit.scarcity.world.play;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Why a rest is over (docs/actions.md, "Resting until whole"). The keys are the client's to put into words. */
enum RestEnd {
    /** It has all its hp, or none to get back. */
    @JsonProperty("whole") WHOLE,
    /** It lost hp, or its life. */
    @JsonProperty("hurt") HURT,
    /** A mob is in sight that wasn't before. */
    @JsonProperty("mob-in-sight") MOB_IN_SIGHT,
    /** Something else ended it early: a noise. */
    @JsonProperty("cut-short") CUT_SHORT
}
