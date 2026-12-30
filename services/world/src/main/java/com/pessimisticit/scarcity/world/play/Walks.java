package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.world.engine.Decider;
import com.pessimisticit.scarcity.world.engine.IntentRejected;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.PickUp;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Walking somewhere, a stretch a request (docs/actions.md, "Going somewhere"): the way is planned over the player's
 * view, its first step is an ordinary intent, those after it are taken in the same advance ({@link March}), and what
 * the player sees at the end says whether to go on. Nothing is kept from one request to the next.
 */
@Component
class Walks {

    private final AreaReader areaReader;
    private final CountedIntents countedIntents;

    Walks(AreaReader areaReader, CountedIntents countedIntents) {
        this.areaReader = areaReader;
        this.countedIntents = countedIntents;
    }

    /**
     * @throws IntentRejected as an intent of {@code caller} would be; nothing was written
     */
    Stage<WalkEnd> go(Controller caller, GoRequest request) {
        String id = request.entity();
        AreaView shown = areaReader.shownTo(caller, id);
        Walker walker = Walker.of(shown, id);
        Optional<Item> found = inPassing(walker, request.loot());
        if (found.isPresent()) {
            return pickUp(caller, request, walker, found.get());
        }
        Course course = request.goal().course(walker);
        Optional<Step.Params> step = course.step(walker);
        if (step.isEmpty()) {
            return Stage.over(countedIntents.standing(caller, id, request.ifVersion()),
                    course.end() == null ? WalkEnd.BLOCKED : course.end());
        }
        March march = new March(caller, walker, course, step.get(), request.loot());
        Intents.Advanced advanced = post(caller, request, walker, Step.INSTANCE.spec(step.get()), march);
        return after(new Stride(walker, new Walker(areaReader.shown(advanced.area()), id), march.last()),
                request, advanced);
    }

    private Intents.Advanced post(Controller caller, GoRequest request, Walker walker, ActionSpec actionSpec,
            Decider then) {
        // The version it was planned on, if the caller names none: what was planned before a change isn't done.
        long version = request.ifVersion() == null ? walker.entity().version() : request.ifVersion();
        return countedIntents.post(caller, new IntentRequest(walker.id(), actionSpec, version, null),
                new Extras(null, then));
    }

    /** What it picks up before it goes on: never with a mob in sight. */
    private static Optional<Item> inPassing(Walker walker, Loot loot) {
        return walker.mobsInSight().isEmpty() ? loot.inReach(walker) : Optional.empty();
    }

    /** An ordinary {@code pick-up} instead of a step; the walk goes on after it. */
    private Stage<WalkEnd> pickUp(Controller caller, GoRequest request, Walker walker, Item item) {
        Intents.Advanced advanced = post(caller, request, walker, PickUp.spec(item.id()), Decider.NONE);
        Meanwhile meanwhile = new Meanwhile(walker, new Walker(areaReader.shown(advanced.area()), walker.id()));
        if (meanwhile.isHurt()) {
            return Stage.over(advanced, WalkEnd.HURT);
        }
        return meanwhile.newcomers().stream().findFirst()
                .map(mob -> new Stage<>(advanced, false, WalkEnd.MOB_IN_SIGHT, mob))
                .orElseGet(() -> Stage.goingOn(advanced));
    }

    private static Stage<WalkEnd> after(Stride stride, GoRequest request, Intents.Advanced advanced) {
        Goal goal = request.goal();
        if (stride.isHurt()) {
            return Stage.over(advanced, WalkEnd.HURT);
        }
        Optional<String> newcomer = stride.newcomer(goal);
        if (newcomer.isPresent()) {
            return new Stage<>(advanced, false, WalkEnd.MOB_IN_SIGHT, newcomer.get());
        }
        return stride.end(goal)
                // There, but for what lies there.
                .filter(end -> end != WalkEnd.ARRIVED || inPassing(stride.after(), request.loot()).isEmpty())
                .map(end -> Stage.over(advanced, end)).orElseGet(() -> Stage.goingOn(advanced));
    }
}
