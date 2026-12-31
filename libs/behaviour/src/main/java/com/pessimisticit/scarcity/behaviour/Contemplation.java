package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.rules.Wait;
import java.util.stream.Stream;

/**
 * {@code behaviour}, but now and then a pause of {@code duration} game seconds instead, so that mobs aren't all
 * business: worth as much as makes it {@code share} of the turns if all weights are equal, so it needs no draw of its
 * own.
 */
record Contemplation(Behaviour behaviour, double share, double duration) implements Behaviour {

    @Override
    public Options options(Situation turn) {
        Options options = behaviour.options(turn);
        if (!options.taken() || share == 0.0) {
            return options;
        }
        double worth = options.plans().stream().mapToDouble(Plan::worth).sum();
        Plan pause = Plan.of(Wait.INSTANCE.spec(new Wait.Params(duration)))
                .withWorth(worth * share / (1.0 - share));
        return new Options(Stream.concat(options.plans().stream(), Stream.of(pause)).toList(), options.mind());
    }
}
