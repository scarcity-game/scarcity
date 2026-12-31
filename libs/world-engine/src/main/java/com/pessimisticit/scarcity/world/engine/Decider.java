package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Heard;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.UnseenAttack;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.util.Objects;
import java.util.Optional;
import tools.jackson.databind.JsonNode;

/**
 * Decides, inside an advance, the turns of entities whose controller is an intelligence service
 * (docs/actions.md, "Game time" and "Intelligence services"): the advance goes on past them, and
 * stops only for a turn no decider takes (a player's) or one it can't decide now.
 * The engine stays pure: the caller's decider may call out (world asks the service over HTTP).
 */
public interface Decider {

    /** Decides nothing: every advance stops at the first idle controlled entity. */
    Decider NONE = new NoDecider();

    /** Whether this controller's turns are decided within the advance. */
    boolean decides(Controller controller);

    /**
     * The action for {@code turn}, the area's active entity, in {@code areaView} as the advance has
     * it now. Empty: no decision now (the service is down, the advance has run long enough); the
     * advance stops with the turn up, and the caller decides it later.
     */
    Optional<Decision> decide(AreaView areaView, Turn turn);

    /**
     * The mob {@code id} heard a noise (docs/actions.md, "Hearing"), told as it sounds: before any later turn of the
     * advance. The advance itself keeps nothing of it.
     */
    default void heard(String id, Heard heard) {
    }

    /**
     * The mob {@code id} was attacked by one it didn't perceive (docs/actions.md, "Unseen attacks"), told as
     * {@link #heard} is.
     */
    default void attacked(String id, UnseenAttack unseenAttack) {
    }

    /** A decided turn: the action and the draws behind it ({@code reported}, null for none), as an intent's. */
    record Decision(ActionSpec actionSpec, JsonNode reported) {
        public Decision {
            Objects.requireNonNull(actionSpec, "actionSpec");
            reported = reported == null ? null : reported.deepCopy();
        }

        @Override
        public JsonNode reported() {
            return reported == null ? null : reported.deepCopy();
        }
    }
}
