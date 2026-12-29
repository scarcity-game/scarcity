package com.pessimisticit.scarcity.world.play;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;

/**
 * The 200 body of play that takes several requests, after one of them (docs/actions.md, "Going somewhere" and "Resting
 * until whole").
 *
 * @param <E> why it can be over
 * @param advanced the action's advance, as an intent's; where things stand when none was started
 * @param more whether to ask again
 * @param ended why not; null when there is more
 * @param mob the nearest one that came into sight, when that is why
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
record Stage<E extends Enum<E>>(@JsonUnwrapped Intents.Advanced advanced, boolean more, E ended, String mob) {

    static <E extends Enum<E>> Stage<E> goingOn(Intents.Advanced advanced) {
        return new Stage<>(advanced, true, null, null);
    }

    static <E extends Enum<E>> Stage<E> over(Intents.Advanced advanced, E end) {
        return new Stage<>(advanced, false, end, null);
    }
}
