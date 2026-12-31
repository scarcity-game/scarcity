package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Situation;
import java.util.List;

/** All that any of {@code behaviours} would do, for the weights to draw from: they have no order. */
record Either(List<Behaviour> behaviours) implements Behaviour {

    @Override
    public Options options(Situation turn) {
        return new Options(behaviours.stream().flatMap(behaviour -> behaviour.options(turn).minded().stream()).toList(),
                turn.memory().mind());
    }
}
