package com.pessimisticit.scarcity.microbe;

import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.world.model.rules.Wait;
import org.springframework.stereotype.Component;

/** {@code wait} for the configured duration, unless there is somebody to strike in reach ({@link Prey#inReach}). */
@Component
public final class WaitChoice implements Choice {

    private final Wait.Params params;

    public WaitChoice(MicrobeProperties microbeProperties) {
        this.params = new Wait.Params(microbeProperties.waitSettings().duration());
    }

    @Override
    public String name() {
        return Wait.INSTANCE.name();
    }

    @Override
    public Plan plan(Situation situation) {
        if (new Prey(situation).inReach().isPresent()) {
            return Plan.none("there is somebody to strike");
        }
        return Plan.of(Wait.INSTANCE.spec(params));
    }
}
