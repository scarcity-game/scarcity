package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.List;
import java.util.Optional;

/** One step of a walk, as the player sees it: the walker {@code before} it and {@code after} it. */
record Stride(Walker before, Walker after, Step.Params step) {

    /** Whether it cost hp, or its life. */
    boolean isHurt() {
        if (!after.shown().exists(after.id())) {
            return true;
        }
        Double had = before.entity().hp();
        Double has = after.entity().hp();
        return had != null && has != null && has < had;
    }

    /**
     * The nearest mob in sight that wasn't before. Not the one gone up to: a chase goes on when it is seen again round
     * a corner.
     */
    Optional<String> newcomer(Goal goal) {
        List<String> known = before.mobsInSight();
        return after.mobsInSight().stream().filter(mob -> !known.contains(mob) && !goal.isUpTo(mob)).findFirst();
    }

    /**
     * Why the walk to {@code goal} is over after it, if it is. One still under way, as another's turn came first, says
     * nothing yet.
     */
    Optional<WalkEnd> end(Goal goal) {
        if (!after.entity().idle()) {
            return Optional.empty();
        }
        return goal.reached(after).or(() -> {
            if (after.position().distanceTo(step.to()) > Walker.ROUNDING) {
                return Optional.of(WalkEnd.CUT_SHORT);
            }
            return goal.isOneStep(before) ? Optional.of(WalkEnd.ONE_STEP) : Optional.empty();
        });
    }
}
