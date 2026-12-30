package com.pessimisticit.scarcity.world.play;

import java.util.List;

/** What an entity went through in one action, as the player sees it: itself {@code before} and {@code after} it. */
record Meanwhile(Walker before, Walker after) {

    /** Less hp than this apart is rounding. */
    private static final double ROUNDING = 1e-6;

    /** Whether it cost hp, beyond what it regained, or its life. */
    boolean isHurt() {
        if (!after.shown().exists(after.id())) {
            return true;
        }
        double time = after.shown().time();
        Double unhurt = before.entity().asOf(time).hp();
        Double has = after.entity().asOf(time).hp();
        return unhurt != null && has != null && has < unhurt - ROUNDING;
    }

    /** The mobs in sight that weren't before, nearest first. */
    List<String> newcomers() {
        List<String> known = before.mobsInSight();
        return after.mobsInSight().stream().filter(mob -> !known.contains(mob)).toList();
    }
}
