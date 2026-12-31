package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Situation;

/** {@code behaviour}, but only on the turns that {@code when} holds. */
record Only(Condition when, Behaviour behaviour) implements Behaviour {

    /** Something about the mob on a turn. */
    interface Condition {
        boolean holds(Situation turn);
    }

    @Override
    public Options options(Situation turn) {
        return when.holds(turn) ? behaviour.options(turn) : Options.pass(turn);
    }
}
