package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.pessimisticit.scarcity.world.model.ActionSpec;

/**
 * One way an entity could act (docs/actions.md, "Options").
 *
 * @param actionSpec what a controller would send
 * @param range how far away its aim is; null for one that is aimed at nothing
 * @param refusal why it can't start from where the entity stands; null when it can
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Option(@JsonUnwrapped ActionSpec actionSpec, @JsonUnwrapped Range range, Refusal refusal) {

    /** What is wrong with where the entity stands. */
    public enum Refusal {
        /** Its aim is further away than the action reaches. */
        @JsonProperty("too-far") TOO_FAR,
        /** It is near enough, but behind a wall. */
        @JsonProperty("in-the-way") IN_THE_WAY
    }
}
