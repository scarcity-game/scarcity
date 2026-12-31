package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.combat.Reach;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.Hostiles;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.util.List;
import java.util.Optional;

/**
 * Whom a mob goes for and the way to them, worked out once per turn (several behaviours ask): the nearest creature in
 * range it is hostile to ({@link Hostiles#nearest}).
 */
public class Quarry {

    private final Paths paths;
    /** What this thread's turn has: the behaviours ask one after the other. */
    private final ThreadLocal<Sighting> sightings;

    public Quarry(Paths paths) {
        this.paths = paths;
        this.sightings = new ThreadLocal<>();
    }

    /** The target of a turn, told by its view: what the mob has in mind changes from one behaviour to the next. */
    private static final class Sighting {

        private final AreaView areaView;
        private final Entity target;
        /** Empty: there is no way; null: not looked for yet. */
        private List<Position> route;

        Sighting(Situation turn) {
            this.areaView = turn.areaView();
            this.target = new Hostiles(turn).nearest().orElse(null);
        }
    }

    private Sighting sighting(Situation turn) {
        Sighting last = sightings.get();
        if (last == null || last.areaView != turn.areaView()) {
            last = new Sighting(turn);
            sightings.set(last);
        }
        return last;
    }

    /** The creature to fight this turn, if there is one in range. */
    public Optional<Entity> target(Situation turn) {
        return Optional.ofNullable(sighting(turn).target);
    }

    /** The target, if it can be struck from where the mob stands. */
    Optional<Entity> inReach(Situation turn) {
        return target(turn).filter(target -> new Reach(turn.entity(), target).inReach(turn.areaView()));
    }

    /**
     * The waypoints to where the hunter strikes the target from ({@link Approach}), round every wall and other
     * obstacle as they are this turn ({@link Paths}); empty with no target, no speed or no way there.
     */
    public Optional<List<Position>> route(Situation turn) {
        Sighting sighting = sighting(turn);
        if (sighting.route == null) {
            sighting.route = target(turn).flatMap(target -> plan(turn, target)).orElse(List.of());
        }
        return Optional.of(sighting.route).filter(route -> !route.isEmpty());
    }

    /**
     * Where this turn's step along {@link #route} ends. Empty with no way, or when world would refuse the step
     * ({@link Leg#step}): then somebody is in the way, and waiting gives them their turn to move.
     */
    Optional<Position> step(Situation turn) {
        return route(turn).flatMap(route -> route.stream().findFirst())
                .flatMap(corner -> new Leg(turn.entity().position(), corner)
                        .step(turn.areaView(), turn.entity().id(), paths.limit(turn)));
    }

    private Optional<List<Position>> plan(Situation turn, Entity target) {
        Entity self = turn.entity();
        if (self.speed() == null || self.radius() == null) {
            return Optional.empty();
        }
        return new Approach(paths, turn, target).route();
    }
}
