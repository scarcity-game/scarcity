package com.pessimisticit.scarcity.hunting;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.hunting.BehaviourSettings.ContemplateSettings;
import com.pessimisticit.scarcity.world.model.rules.Wait;
import java.util.stream.Stream;

/**
 * {@code behaviour}, but now and then a pause instead, so that mobs aren't all business: worth as much as makes it the
 * settings' share of the turns if all weights are equal, so it needs no draw of its own.
 */
record Contemplation(Behaviour behaviour, ContemplateSettings settings) implements Behaviour {

    @Override
    public Options options(Situation turn) {
        Options options = behaviour.options(turn);
        double share = settings.share();
        if (!options.taken() || share == 0.0) {
            return options;
        }
        double worth = options.plans().stream().mapToDouble(Plan::worth).sum();
        Plan pause = Plan.of(Wait.INSTANCE.spec(new Wait.Params(settings.duration())))
                .withWorth(worth * share / (1.0 - share));
        return new Options(Stream.concat(options.plans().stream(), Stream.of(pause)).toList(), options.mind());
    }
}
