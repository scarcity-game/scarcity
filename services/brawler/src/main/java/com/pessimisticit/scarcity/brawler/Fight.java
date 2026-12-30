package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.combat.Reach;
import com.pessimisticit.scarcity.combat.Tactics;
import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.CommonProperties;
import com.pessimisticit.scarcity.hunting.Quarry;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * What a brawler could do about its quarry ({@link Quarry#target}) and how much each is worth ({@link Tactics}), worked
 * out once per turn and shared by the choices ({@link FightChoice}).
 */
final class Fight {

    private final Quarry quarry;
    private final double maxDistance;
    private final Tactics tactics;
    private Situation situation;
    private Map<String, Plan> lastPlans;

    /**
     * @param maxDistance the longest step, in metres
     * @param commonProperties which choices are switched off: nothing is weighed against what it may not do
     */
    Fight(Quarry quarry, double maxDistance, CommonProperties commonProperties) {
        this.quarry = quarry;
        this.maxDistance = maxDistance;
        this.tactics = new Tactics(commonProperties.weights().keySet().stream().filter(commonProperties::allows)
                .collect(Collectors.toSet()));
        this.lastPlans = Map.of();
    }

    /** Whether there is somebody to fight. */
    boolean on(Situation turn) {
        return quarry.target(turn).isPresent();
    }

    /** Whether there is somebody to fight that it can neither strike nor step nearer to. */
    boolean cutOff(Situation turn) {
        return quarry.target(turn).filter(foe -> !new Reach(turn.entity(), foe).inReach(turn.areaView())
                && quarry.step(turn, maxDistance).isEmpty()).isPresent();
    }

    /** The plans worth considering, by action name; none with nobody to fight, or nothing to do about them. */
    synchronized Map<String, Plan> plans(Situation turn) {
        if (turn != situation) {
            lastPlans = quarry.target(turn).map(foe -> plans(turn, foe)).orElse(Map.of());
            situation = turn;
        }
        return lastPlans;
    }

    private Map<String, Plan> plans(Situation turn, Entity foe) {
        Actor self = new Actor(turn.entity().id(), turn.entity(), turn.areaView());
        Tactics.Approach approach = new Reach(turn.entity(), foe).inReach(turn.areaView()) ? null
                : quarry.step(turn, maxDistance).map(to -> new Tactics.Approach(to, metres(turn))).orElse(null);
        return tactics.moves(self, foe, turn.factions(), approach).entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey,
                        move -> Plan.of(move.getValue().actionSpec()).withWorth(move.getValue().worth())));
    }

    /** How far it is along the way to the quarry, which there is. */
    private double metres(Situation turn) {
        Position from = turn.entity().position();
        double metres = 0.0;
        for (Position corner : quarry.route(turn).orElse(List.of())) {
            metres += from.distanceTo(corner);
            from = corner;
        }
        return metres;
    }
}
