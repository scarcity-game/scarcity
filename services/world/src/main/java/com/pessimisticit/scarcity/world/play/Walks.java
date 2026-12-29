package com.pessimisticit.scarcity.world.play;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.pessimisticit.scarcity.world.engine.IntentRejected;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Walking somewhere, a step a request (docs/actions.md, "Going somewhere"): the way is planned over the player's view,
 * its first step is an ordinary intent, and what the player sees after it says whether to go on. Nothing is kept from
 * one request to the next.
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
     * The 200 body.
     *
     * @param advanced the step's advance, as an intent's; where things stand when no step was taken
     * @param more whether there is more to walk
     * @param ended why there isn't; null when there is
     * @param mob the nearest one that came into sight, when that is why
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record Walked(@JsonUnwrapped Intents.Advanced advanced, boolean more, WalkEnd ended, String mob) {

        private static Walked over(Intents.Advanced advanced, WalkEnd end) {
            return new Walked(advanced, false, end, null);
        }
    }

    /**
     * @throws IntentRejected as an intent of {@code caller} would be; nothing was written
     */
    Walked go(Controller caller, GoRequest request) {
        String id = request.entity();
        AreaView shown = areaReader.shownWith(id);
        if (!caller.equals(shown.peek(id).controller())) {
            throw new IntentRejected(IntentRejected.Reason.NOT_CONTROLLED, "the caller doesn't control " + id);
        }
        Walker walker = Walker.of(shown, id);
        Course course = request.goal().course(walker);
        Optional<Step.Params> step = course.step(walker);
        if (step.isEmpty()) {
            return Walked.over(countedIntents.standing(caller, id, request.ifVersion()),
                    course.end() == null ? WalkEnd.BLOCKED : course.end());
        }
        // The version the way was planned on, if the caller names none: a step planned before a change isn't taken.
        long version = request.ifVersion() == null ? walker.entity().version() : request.ifVersion();
        Intents.Advanced advanced = countedIntents.post(caller,
                new IntentRequest(id, Step.INSTANCE.spec(step.get()), version, null));
        return after(new Stride(walker, new Walker(areaReader.shown(advanced.area()), id), step.get()),
                request.goal(), advanced);
    }

    private static Walked after(Stride stride, Goal goal, Intents.Advanced advanced) {
        if (stride.isHurt()) {
            return Walked.over(advanced, WalkEnd.HURT);
        }
        Optional<String> newcomer = stride.newcomer(goal);
        if (newcomer.isPresent()) {
            return new Walked(advanced, false, WalkEnd.MOB_IN_SIGHT, newcomer.get());
        }
        return stride.end(goal).map(end -> Walked.over(advanced, end))
                .orElseGet(() -> new Walked(advanced, true, null, null));
    }
}
