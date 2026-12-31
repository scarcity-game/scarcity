package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Mind.Mode;
import java.util.List;

/**
 * While it flees ({@link Mode#FLEE}) it gets out of its foes' sight ({@link Flight}) and rests there. Cornered, it
 * strikes if it can.
 */
record Flee(Flight flight, Blow blow, Pause pause) implements Behaviour {

    @Override
    public Options options(Situation turn) {
        Mind mind = turn.memory().mind();
        if (mind == null || mind.mode() != Mode.FLEE) {
            return Options.pass(turn);
        }
        if (flight.hidden(turn)) {
            return new Options(List.of(pause.plan()), mind.toward(null).leaving(null));
        }
        return flight.run(turn, mind.goal())
                .map(run -> new Options(List.of(run.plan()), mind.toward(run.goal()).leaving(null)))
                .orElseGet(() -> new Options(List.of(blow.plan(turn).orElseGet(pause::plan)),
                        mind.toward(null).leaving(null)));
    }
}
