package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.world.engine.Decider;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Heard;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.UnseenAttack;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.util.Optional;

/** The turns the caller has decided on beforehand ({@code own}), and all others by {@code services}. */
record OwnFirst(Decider own, Decider services) implements Decider {

    @Override
    public boolean decides(Controller controller) {
        return own.decides(controller) || services.decides(controller);
    }

    @Override
    public Optional<Decision> decide(AreaView areaView, Turn turn) {
        Optional<Decision> decision = own.decides(turn.controller()) ? own.decide(areaView, turn) : Optional.empty();
        return decision.isPresent() || !services.decides(turn.controller()) ? decision
                : services.decide(areaView, turn);
    }

    @Override
    public void attacked(String id, UnseenAttack unseenAttack) {
        services.attacked(id, unseenAttack);
    }

    @Override
    public void heard(String id, Heard heard) {
        services.heard(id, heard);
    }
}
