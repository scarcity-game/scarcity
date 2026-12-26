package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.util.Optional;

/** {@link Decider#NONE}. */
final class NoDecider implements Decider {

    @Override
    public boolean decides(Controller controller) {
        return false;
    }

    @Override
    public Optional<Decision> decide(AreaView areaView, Turn turn) {
        return Optional.empty();
    }
}
