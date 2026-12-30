package com.pessimisticit.scarcity.controller;

import com.pessimisticit.scarcity.world.model.Draws;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.random.RandomGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Draws the next choice by weight, times what each plan says it is worth this turn. The candidates are the
 * {@link #eligible} ones (among the actions the entity can take, weight above 0); {@link Planner} plans each and the
 * draw is only among those whose plan is feasible. Nothing is remembered between turns: a choice that was
 * infeasible, or that world refused, is a candidate again on the next turn.
 */
@Service
public class Chooser {

    private final List<Choice> choices;
    private final Map<Choice, Double> weights;
    private final RandomGenerator rng;

    /** Every {@link Choice} bean, weighted by {@code controller.weights}. */
    @Autowired
    public Chooser(List<Choice> choices, CommonProperties commonProperties, RandomGenerator rng) {
        this(choices, commonProperties.weights(), rng);
    }

    /**
     * @param weights choice name to weight (each {@code >= 0}); every name must be one of
     *                {@code choices}, a missing one is 0
     */
    public Chooser(List<Choice> choices, Map<String, Double> weights, RandomGenerator rng) {
        this.weights = new HashMap<>();
        this.choices = List.copyOf(choices);
        this.rng = rng;
        Map<String, Choice> byName = new HashMap<>();
        this.choices.forEach(choice -> byName.put(choice.name(), choice));
        weights.forEach((name, weight) -> {
            Choice choice = byName.get(name);
            if (choice == null) {
                throw new IllegalArgumentException("controller.weights: unknown choice '" + name + "', known "
                        + byName.keySet());
            }
            this.weights.put(choice, weight);
        });
    }

    /** The choices an entity with {@code actions} may take at all: among them, weight above 0, in order. */
    public List<Choice> eligible(Collection<String> actions) {
        List<Choice> eligible = new ArrayList<>();
        for (Choice choice : choices) {
            if (weights.getOrDefault(choice, 0.0) > 0 && actions.contains(choice.name())) {
                eligible.add(choice);
            }
        }
        return List.copyOf(eligible);
    }

    /**
     * The next pick among the choices of {@code plans}, some of the {@link #eligible} ones, whose plan is feasible, by
     * weight times {@link Choice.Plan#worth}; empty if there are none.
     */
    public synchronized Optional<Pick> pick(Map<Choice, Choice.Plan> plans) {
        List<Choice> feasible = plans.keySet().stream().filter(choice -> plans.get(choice).feasible()).toList();
        if (feasible.isEmpty()) {
            return Optional.empty();
        }
        int index = new Draws(rng).categorical(feasible.stream()
                .map(choice -> weights.get(choice) * plans.get(choice).worth()).toList()).value();
        return Optional.of(new Pick(feasible.get(index), feasible.stream().map(Choice::name).toList()));
    }

    /**
     * A drawn choice; the draw itself is not reported.
     *
     * @param names   the feasible choices it was drawn from, in order
     */
    public record Pick(Choice choice, List<String> names) {
        public Pick {
            names = List.copyOf(names);
        }
    }
}
