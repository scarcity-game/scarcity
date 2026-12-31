package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Mind;
import java.util.List;
import java.util.Optional;

/**
 * What a {@link Behaviour} makes of a turn. With {@code plans} it takes the turn, and one of them is drawn by weight
 * and worth; with none it lets the turn pass to the next behaviour.
 *
 * @param plans at most one for an action
 * @param mind what the mob has in mind: with a plan that says nothing else, or for the behaviours the turn passes to;
 *        null: nothing
 */
public record Options(List<Plan> plans, Mind mind) {

    public Options {
        plans = List.copyOf(plans);
    }

    /** It lets {@code turn} pass. */
    static Options pass(Situation turn) {
        return pass(turn.memory().mind());
    }

    /** It lets the turn pass, leaving {@code mind}. */
    static Options pass(Mind mind) {
        return new Options(List.of(), mind);
    }

    /** It takes {@code turn} with {@code plan}, or lets it pass without one. */
    static Options of(Situation turn, Optional<Plan> plan) {
        return new Options(plan.stream().toList(), turn.memory().mind());
    }

    /** Whether it takes the turn. */
    boolean taken() {
        return !plans.isEmpty();
    }

    /** The plans, each with what the mob has in mind if it is the one drawn. */
    List<Plan> minded() {
        return plans.stream().map(plan -> plan.mind() == null ? plan.withMind(mind) : plan).toList();
    }
}
