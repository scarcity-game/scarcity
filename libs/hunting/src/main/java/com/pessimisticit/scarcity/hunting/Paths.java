package com.pessimisticit.scarcity.hunting;

import com.pessimisticit.scarcity.pathfinding.Pathfinder;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * {@link Pathfinder#path}, each search in a {@code <principal>.path} observation (a span and a timer) tagged with
 * what it is for, {@code quarry}, {@code trail}, {@code search}, {@code noise}, {@code flee} or {@code roam}, so a
 * trace shows what pathfinding costs a turn (#592).
 */
public class Paths {

    /** What a search is for: the {@code purpose} tag. */
    public enum Purpose {
        /** The way to where the hunter strikes its target from ({@link Quarry}). */
        QUARRY,
        /** The way to the stairs its quarry left by ({@link Trail}). */
        TRAIL,
        /** The way to where it last saw a foe ({@link Roaming}). */
        SEARCH,
        /** The way toward a noise it heard ({@link Roaming}). */
        NOISE,
        /** The way to where its foes can't see it. */
        FLEE,
        /** The way to a drawn point ({@link Roaming}). */
        ROAM;

        String tag() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private final ObservationRegistry observations;
    private final String name;

    /** @param principal the service whose searches they are: the observation's prefix */
    public Paths(ObservationRegistry observations, String principal) {
        this.observations = observations;
        this.name = principal + ".path";
    }

    /** {@code new Pathfinder(view, moverId).path(to)}. */
    public Optional<List<Position>> path(Purpose purpose, AreaView view, String moverId, Position to) {
        return Observation.createNotStarted(name, observations)
                .lowCardinalityKeyValue("purpose", purpose.tag())
                .observe(() -> new Pathfinder(view, moverId).path(to));
    }

    /**
     * Where a step at most {@code limit} metres along the way to {@code to} ends; empty with no way there, or when
     * world would refuse the step ({@link Leg#step}).
     */
    public Optional<Position> step(Purpose purpose, AreaView view, String moverId, Position to, double limit) {
        return path(purpose, view, moverId, to).flatMap(route -> route.stream().findFirst())
                .flatMap(corner -> new Leg(view.peek(moverId).position(), corner).step(view, moverId, limit));
    }
}
