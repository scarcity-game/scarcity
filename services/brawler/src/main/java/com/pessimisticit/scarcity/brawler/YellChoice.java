package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.hunting.Alarm;
import com.pessimisticit.scarcity.world.model.rules.Yell;

/**
 * {@code yell}, feasible as it first notices a foe ({@link Alarm#yells}); then no other choice is
 * ({@link CalmChoice}).
 */
record YellChoice(Alarm alarm) implements Choice {

    @Override
    public String name() {
        return Yell.NAME;
    }

    @Override
    public Plan plan(Situation situation) {
        return alarm.yells(situation)
                ? Plan.of(Yell.specFor()).withMind(alarm.after(situation, situation.memory().mind()))
                : Plan.none("no new foe in sight");
    }
}
