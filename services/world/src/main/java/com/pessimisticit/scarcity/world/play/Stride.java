package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.Optional;

/** One request's stretch of a walk, as the player sees it: the walker before and after, and its last {@code step}. */
record Stride(Walker before, Walker after, Step.Params step) {

    private Meanwhile meanwhile() {
        return new Meanwhile(before, after);
    }

    /** {@link Meanwhile#isHurt}. */
    boolean isHurt() {
        return meanwhile().isHurt();
    }

    /**
     * The nearest mob in sight that wasn't before. Not the one gone up to: a chase goes on when it is seen again round
     * a corner.
     */
    Optional<String> newcomer(Goal goal) {
        return meanwhile().newcomers().stream().filter(mob -> !goal.isUpTo(mob)).findFirst();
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
