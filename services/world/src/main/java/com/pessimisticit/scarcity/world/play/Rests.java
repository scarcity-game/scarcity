package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.world.engine.IntentRejected;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Rest;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Resting until whole, a {@code rest} a request (docs/actions.md, "Resting until whole"): an ordinary intent, and what
 * the player sees after it says whether to go on. Nothing is kept from one request to the next.
 */
@Component
class Rests {

    /** Seconds by which a rest may seem to end early. */
    private static final double ROUNDING = 1e-6;

    private final AreaReader areaReader;
    private final CountedIntents countedIntents;

    Rests(AreaReader areaReader, CountedIntents countedIntents) {
        this.areaReader = areaReader;
        this.countedIntents = countedIntents;
    }

    /**
     * @throws IntentRejected as an intent of {@code caller} would be; nothing was written
     */
    Stage<RestEnd> rest(Controller caller, RestRequest request) {
        String id = request.entity();
        AreaView shown = areaReader.shownTo(caller, id);
        Walker before = new Walker(shown, id);
        if (isWhole(before)) {
            return Stage.over(countedIntents.standing(caller, id, request.ifVersion()), RestEnd.WHOLE);
        }
        // The version it was found hurt on, if the caller names none: whole by then, the rest would be refused.
        long version = request.ifVersion() == null ? before.entity().version() : request.ifVersion();
        Rest.Params rest = new Rest.Params(Rest.MAX_DURATION, true);
        Intents.Advanced advanced = countedIntents.post(caller,
                new IntentRequest(id, Rest.INSTANCE.spec(rest), version, null));
        return after(new Meanwhile(before, new Walker(areaReader.shown(advanced.area()), id)), advanced);
    }

    private static boolean isWhole(Walker walker) {
        return Rest.INSTANCE.isWhole(new Actor(walker.id(), walker.entity(), walker.shown()));
    }

    private static Stage<RestEnd> after(Meanwhile meanwhile, Intents.Advanced advanced) {
        if (meanwhile.isHurt()) {
            return Stage.over(advanced, RestEnd.HURT);
        }
        List<String> newcomers = meanwhile.newcomers();
        if (!newcomers.isEmpty()) {
            return new Stage<>(advanced, false, RestEnd.MOB_IN_SIGHT, newcomers.getFirst());
        }
        Walker after = meanwhile.after();
        if (!after.entity().idle()) {
            // Still under way, as another's turn came first: it says nothing yet.
            return Stage.goingOn(advanced);
        }
        if (isWhole(after)) {
            return Stage.over(advanced, RestEnd.WHOLE);
        }
        double full = meanwhile.before().shown().time() + Rest.MAX_DURATION;
        return advanced.time() < full - ROUNDING ? Stage.over(advanced, RestEnd.CUT_SHORT) : Stage.goingOn(advanced);
    }
}
