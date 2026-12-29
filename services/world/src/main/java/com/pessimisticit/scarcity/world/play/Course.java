package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.Step;
import com.pessimisticit.scarcity.world.model.rules.UpTo;
import java.util.List;
import java.util.Optional;

/**
 * The way a walk takes from where the walker stands, or why it is over there and then.
 *
 * @param legs the end of each straight leg as it will be walked, the first one not where the walker is; none when it is
 *     over
 * @param end why it is over; null when there is a way to walk
 * @param first where the first step heads: the first leg's end, or past where the way is cut when the creature it goes
 *     up to is moving. Null when it is over
 * @param upTo how near to whom a step ends sooner; null: it doesn't
 */
record Course(List<Position> legs, WalkEnd end, Position first, UpTo upTo) {

    static Course over(WalkEnd end) {
        return new Course(List.of(), end, null, null);
    }

    /** {@code legs}, at least one, as they are. */
    static Course along(List<Position> legs) {
        return new Course(legs, null, legs.getFirst(), null);
    }

    /** The first step of {@code walker} on it; empty when it is over, or something stops it from starting. */
    Optional<Step.Params> step(Walker walker) {
        return end == null ? walker.stepToward(first, upTo) : Optional.empty();
    }
}
