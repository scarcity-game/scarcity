package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.hunting.Alarm;
import com.pessimisticit.scarcity.world.model.Mind;

/**
 * {@code choice}, but not feasible on a turn the fighter yells ({@link YellChoice}). It keeps in mind that there was a
 * foe in sight.
 */
record CalmChoice(Choice choice, Alarm alarm) implements Choice {

    @Override
    public String name() {
        return choice.name();
    }

    @Override
    public Plan plan(Situation situation) {
        if (alarm.yells(situation)) {
            return Plan.none("it yells first");
        }
        Plan plan = choice.plan(situation);
        Mind mind = plan.mind() == null ? situation.memory().mind() : plan.mind();
        return plan.feasible() ? plan.withMind(alarm.after(situation, mind)) : plan;
    }
}
