package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.combat.Tactics;
import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.CommonProperties;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import java.util.List;
import java.util.stream.Collectors;

/**
 * It weighs all it could do about its {@link Quarry} ({@link Tactics}, which the fight simulator shares): strike,
 * throw, step nearer, equip, drink. With nobody to fight, or nothing worth doing about them, it lets the turn pass.
 */
final class Fight implements Behaviour {

    private final Quarry quarry;
    private final Tactics tactics;

    /** @param commonProperties which actions are switched off: nothing is weighed against what it may not do */
    Fight(Quarry quarry, CommonProperties commonProperties) {
        this.quarry = quarry;
        this.tactics = new Tactics(commonProperties.weights().keySet().stream().filter(commonProperties::allows)
                .collect(Collectors.toSet()));
    }

    @Override
    public Options options(Situation turn) {
        return new Options(quarry.target(turn).map(foe -> plans(turn, foe)).orElse(List.of()), turn.memory().mind());
    }

    /** Whether there is somebody to fight. */
    boolean on(Situation turn) {
        return quarry.target(turn).isPresent();
    }

    /** Whether there is somebody to fight that it can neither strike nor step nearer to. */
    boolean cutOff(Situation turn) {
        return on(turn) && quarry.inReach(turn).isEmpty() && quarry.step(turn).isEmpty();
    }

    private List<Plan> plans(Situation turn, Entity foe) {
        Actor self = new Actor(turn.entity().id(), turn.entity(), turn.areaView());
        Tactics.Approach approach = quarry.inReach(turn).isPresent() ? null
                : quarry.step(turn).map(to -> new Tactics.Approach(to, metres(turn))).orElse(null);
        return tactics.moves(self, foe, turn.factions(), approach).values().stream()
                .map(move -> Plan.of(move.actionSpec()).withWorth(move.worth())).toList();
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
