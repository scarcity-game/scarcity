package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import tools.jackson.databind.node.ObjectNode;

/**
 * An intelligence service's answer to a {@link TurnRequest} (docs/actions.md, "Intelligence
 * services"): the intent's body without {@code entity} and {@code ifVersion}, which world sets
 * from the turn. Keys it doesn't know are ignored, as in {@link Memory}; not those of the action.
 *
 * @param reported the draws behind the choice, logged verbatim; null for none
 * @param mind what the service keeps in mind for the entity from now on, saved with the action and sent with its next
 *     turn; null leaves it as it was
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record TurnAnswer(
        @JsonProperty(required = true) ActionSpec actionSpec,
        ObjectNode reported,
        Mind mind) {

    public TurnAnswer {
        Check.of("actionSpec").required(actionSpec);
        reported = reported == null ? null : reported.deepCopy();
    }

    /** A copy: an {@code ObjectNode} is mutable, and the record must stay immutable. */
    @Override
    public ObjectNode reported() {
        return reported == null ? null : reported.deepCopy();
    }
}
