package com.pessimisticit.scarcity.controller;

import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Faction;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.util.Map;
import java.util.Objects;

/**
 * One thing a controller may decide to do. Every turn, {@link Player} asks each choice the entity
 * may take for a plan first, and the {@link Chooser} draws by weight only among the choices whose
 * plan is feasible: one that world should accept now. A choice works out its params from the
 * game state, as a player would.
 */
public interface Choice {

    /** The key of its weight in {@code controller.weights}, and its name in {@code reported.choices}. */
    String name();

    /**
     * What it would do for the entity now: a feasible plan, or {@link Plan#none} with why not
     * (the stairs are out of reach, no clear step was found). A choice found infeasible is left out
     * of this turn's draw only; it is asked again on the next turn.
     */
    Plan plan(Situation situation);

    /**
     * The turn as the entity sees it: the turn, the entity as world holds it now, every entity in
     * its area it is told of (read once per turn, the entity itself included as it is now), the faction
     * relations it plays by (docs/resources.md, "Factions"), and what it remembers (docs/actions.md,
     * "Memory"). There is nothing else: in endpoint mode
     * a service never calls world, so a choice works from this alone.
     */
    record Situation(TurnFrame turnFrame, Entity entity, AreaView areaView, Map<String, Faction> factions,
            Memory memory) {
        public Situation {
            factions = Map.copyOf(factions);
        }

        /** With nothing remembered. */
        public Situation(TurnFrame turnFrame, Entity entity, AreaView areaView, Map<String, Faction> factions) {
            this(turnFrame, entity, areaView, factions, Memory.NONE);
        }

        /** A turn told over the socket, which carries no game: the standard relations. */
        public Situation(TurnFrame turnFrame, Entity entity, AreaView areaView) {
            this(turnFrame, entity, areaView, Factions.standard());
        }
    }

    /**
     * What a choice decided: the action ({@code null}: not feasible now, and {@code reason} says
     * why). The draws it made to plan it are not reported. {@code mind} is what to keep in mind for the entity if it
     * is the one taken, sent back with its next turn (docs/actions.md, "Memory"); null leaves what there is. Only an
     * intelligence service (endpoint mode) has one.
     */
    record Plan(ActionSpec actionSpec, String reason, Mind mind) {
        public Plan {
            if (actionSpec == null) {
                Objects.requireNonNull(reason, "reason");
            }
        }

        /** A feasible plan. */
        public static Plan of(ActionSpec actionSpec) {
            return new Plan(Objects.requireNonNull(actionSpec, "actionSpec"), null, null);
        }

        /** The same plan, keeping {@code newMind} in mind. */
        public Plan withMind(Mind newMind) {
            return new Plan(actionSpec, reason, newMind);
        }

        /** Not feasible now. */
        public static Plan none(String reason) {
            return new Plan(null, reason, null);
        }

        /** Whether world should accept it now. */
        public boolean feasible() {
            return actionSpec != null;
        }
    }
}
