package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;

/**
 * Where a mover stops on its way: the moment it has come within {@code gap} metres of {@code entity}, edge to edge,
 * with no wall between them ({@link Contacts#nearing}).
 */
public record UpTo(@JsonProperty(required = true) String entity, @JsonProperty(required = true) double gap) {

    public UpTo {
        Check.of("entity").text(entity);
        Check.of("gap").nonNegative(gap);
    }
}
