package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.pathfinding.Pathfinder;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.WireNamed;
import com.pessimisticit.scarcity.world.model.rules.Step;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import java.util.List;
import java.util.Optional;

/**
 * How a mob goes somewhere: {@link Pathfinder#path}, each search in a {@code <principal>.path} observation (a span and
 * a timer) tagged with what it is for, a {@link Purpose}, so a trace shows what pathfinding costs a turn (#592).
 */
public class Paths {

    /** What a search is for: the {@code purpose} tag. */
    public enum Purpose implements WireNamed {
        /** The way to where the hunter strikes its target from ({@link Quarry}). */
        QUARRY,
        /** The way to the stairs its quarry left by ({@link Trail}). */
        TRAIL,
        /** The way to where it last saw a foe ({@link Search}). */
        SEARCH,
        /** The way toward a noise it heard ({@link Listening}). */
        NOISE,
        /** The way toward where an unseen attack came from ({@link Tracking}). */
        ATTACKER,
        /** The way to a prize it sees ({@link Grab}). */
        PRIZE,
        /** The way to where its foes can't see it ({@link Flight}), or away from an unseen attack ({@link Retreat}). */
        FLEE,
        /** The way to a drawn point ({@link Roaming}). */
        ROAM;
    }

    private final ObservationRegistry observations;
    private final String name;
    private final double maxDistance;

    /**
     * @param principal the service whose searches they are: the observation's prefix
     * @param maxDistance the longest step, in metres
     */
    public Paths(ObservationRegistry observations, String principal, double maxDistance) {
        this.observations = observations;
        this.name = principal + ".path";
        this.maxDistance = maxDistance;
    }

    /** The longest step it may take, in metres; 0 when it can't. */
    double limit(Situation turn) {
        return turn.entity().radius() == null ? 0.0 : Math.min(maxDistance, turn.entity().stepLimit());
    }

    /** {@code new Pathfinder(view, moverId).path(to)}. */
    Optional<List<Position>> path(Purpose purpose, Situation turn, Position to) {
        return Observation.createNotStarted(name, observations)
                .lowCardinalityKeyValue("purpose", purpose.wireName())
                .observe(() -> new Pathfinder(turn.areaView(), turn.entity().id()).path(to));
    }

    /**
     * Where a step along the way to {@code to} ends; empty when it can't step, with no way there, or when world would
     * refuse the step ({@link Leg#step}).
     */
    Optional<Position> step(Purpose purpose, Situation turn, Position to) {
        double limit = limit(turn);
        if (limit <= 0.0) {
            return Optional.empty();
        }
        return path(purpose, turn, to).flatMap(route -> route.stream().findFirst())
                .flatMap(corner -> new Leg(turn.entity().position(), corner)
                        .step(turn.areaView(), turn.entity().id(), limit));
    }

    /** That step, planned. */
    Optional<Plan> go(Purpose purpose, Situation turn, Position to) {
        return step(purpose, turn, to).map(end -> Plan.of(Step.INSTANCE.spec(new Step.Params(end))));
    }

    /** The same for one that is after no noise any more: it may go back where it was ({@link Mind#left}). */
    Optional<Plan> goAfresh(Purpose purpose, Situation turn, Position to) {
        Mind mind = turn.memory().mind();
        return go(purpose, turn, to).map(plan -> plan.withMind(mind == null ? null : mind.leaving(null)));
    }
}
