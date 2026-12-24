package com.pessimisticit.scarcity.predator;

import com.pessimisticit.scarcity.controller.Choice;

/** The action {@code name}, feasible on the turns the {@link Hunter} plans it: one of them on every turn. */
record HuntChoice(String name, Hunter hunter) implements Choice {

    @Override
    public Plan plan(Situation situation) {
        Plan plan = hunter.plan(situation);
        return plan.actionSpec().type().equals(name) ? plan : Plan.none("it plans to " + plan.actionSpec().type());
    }
}
