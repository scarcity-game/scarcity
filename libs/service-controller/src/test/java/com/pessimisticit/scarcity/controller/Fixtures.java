package com.pessimisticit.scarcity.controller;

import com.pessimisticit.scarcity.world.model.rules.Wait;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/** A controller's choices, built by hand for tests without Spring. */
final class Fixtures {

    static final Map<String, Double> WEIGHTS = Map.of("step", 2.0, "wait", 1.0, "throw", 1.0);

    private Fixtures() {
    }

    /** Three choices ; each plans a wait. */
    static List<Choice> choices() {
        return List.of(named("step"), named("wait"), named("throw"));
    }

    static Choice named(String name) {
        return new Choice() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public Plan plan(Situation situation) {
                return Plan.of(Wait.INSTANCE.spec(new Wait.Params(1.0)));
            }
        };
    }

    static Chooser chooser(Map<String, Double> weights, long seed) {
        return new Chooser(choices(), weights, new SplittableRandom(seed));
    }
}
