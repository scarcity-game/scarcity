package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.controller.Choice;

/** The action {@code name}, feasible on the turns it is worth considering in the {@link Fight}. */
record FightChoice(String name, Fight fight) implements Choice {

    @Override
    public Plan plan(Situation situation) {
        return fight.plans(situation).getOrDefault(name, Plan.none("not possible, or worth little, in a fight now"));
    }
}
