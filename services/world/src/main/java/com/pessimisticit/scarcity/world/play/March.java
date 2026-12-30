package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.world.engine.Decider;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.List;
import java.util.Optional;

/**
 * The steps of a walk that follow its first within the same advance (docs/actions.md, "Going somewhere"), along the way
 * planned at the start. It gives no more of them as soon as anything happens that the player may want to act on, or
 * after {@link #SECONDS}. It reads the true area, so it looks only at what is in the walker's sight. For one advance.
 */
final class March implements Decider {

    /** The most seconds of game time one request walks. */
    static final double SECONDS = 10.0;

    private final Controller controller;
    private final String walker;
    private final Loot loot;
    private final double until;
    private final Entity start;
    private List<Position> legs;
    private Step.Params last;

    /**
     * @param walker as it is before {@code first}, its first step on {@code course}
     */
    March(Controller controller, Walker walker, Course course, Step.Params first, Loot loot) {
        this.controller = controller;
        this.walker = walker.id();
        this.loot = loot;
        this.until = walker.shown().time() + SECONDS;
        this.start = walker.entity();
        // Up to a creature in sight, or with a mob in sight, every step is planned afresh.
        this.legs = course.upTo() == null && walker.mobsInSight().isEmpty() ? course.legs() : List.of();
        this.last = first;
    }

    /** The last step it took. */
    Step.Params last() {
        return last;
    }

    @Override
    public boolean decides(Controller other) {
        return controller.equals(other);
    }

    @Override
    public Optional<Decision> decide(AreaView areaView, Turn turn) {
        if (!turn.entity().equals(walker)) {
            return Optional.empty();
        }
        Walker now = new Walker(areaView, walker);
        legs = legs.stream().dropWhile(end -> isAt(now, end)).toList();
        if (legs.isEmpty() || !isAt(now, last.to()) || areaView.time() + Walker.STEP_SECONDS > until + Walker.ROUNDING
                || isDisturbed(now)) {
            return Optional.empty();
        }
        Optional<Step.Params> next = now.stepToward(legs.getFirst(), null);
        next.ifPresent(step -> last = step);
        return next.map(Step.INSTANCE::spec).map(March::decision);
    }

    private static Decision decision(ActionSpec step) {
        return new Decision(step, null);
    }

    private static boolean isAt(Walker now, Position place) {
        return now.position().distanceTo(place) <= Walker.ROUNDING;
    }

    /** Whether a mob is in sight, it was hurt, or there is something to pick up. */
    private boolean isDisturbed(Walker now) {
        return Meanwhile.isHurt(start, now.entity(), now.shown().time()) || !now.mobsInSight().isEmpty()
                || loot.inReach(now).isPresent();
    }
}
