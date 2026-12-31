package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Situation;
import java.util.List;

/** The first of {@code behaviours} that takes the turn; each sees what those before it left in mind. */
record InOrder(List<Behaviour> behaviours) implements Behaviour {

    @Override
    public Options options(Situation turn) {
        Situation now = turn;
        for (Behaviour behaviour : behaviours) {
            Options options = behaviour.options(now);
            if (options.taken()) {
                return options;
            }
            now = now.minding(options.mind());
        }
        return Options.pass(now);
    }
}
