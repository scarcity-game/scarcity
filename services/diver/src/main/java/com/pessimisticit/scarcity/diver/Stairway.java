package com.pessimisticit.scarcity.diver;

import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.pathfinding.Pathfinder;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.rules.Traverse;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * The stairs down nearest the diver in the turn's area, and the way there, from the entities the
 * turn's {@link Situation} carries, found and planned once per turn (every choice plans before the
 * draw): turns are played one at a time on one thread.
 */
@Component
public class Stairway {

    private Situation situation;
    private Stairs lastStairs;
    private List<Position> lastRoute;
    private boolean routePlanned;

    /** The nearest stairs down in the turn's area, if it has any. */
    public synchronized Optional<Stairs> down(Situation turn) {
        if (turn != situation) {
            Entity self = turn.entity();
            lastStairs = turn.areaView().entities().values().stream()
                    .filter(entity -> entity instanceof Stairs downStairs && downStairs.leadsDown())
                    .map(Stairs.class::cast)
                    .min(Comparator.comparingDouble(downStairs -> downStairs.position().distanceTo(self.position())))
                    .orElse(null);
            lastRoute = null;
            routePlanned = false;
            situation = turn;
        }
        return Optional.ofNullable(lastStairs);
    }

    /**
     * The waypoints from the diver to the nearest stairs down, round every wall and other obstacle
     * as they are this turn ({@link Pathfinder}): empty when there are no stairs down or no way to
     * them. Planned once per turn, from the same entities as {@link #down}, so the first leg is
     * one {@code step} world allows.
     */
    public synchronized Optional<List<Position>> route(Situation turn) {
        Optional<Stairs> stairs = down(turn);
        if (!routePlanned) {
            lastRoute = stairs.flatMap(downStairs -> plan(turn, downStairs.position())).orElse(null);
            routePlanned = true;
        }
        return Optional.ofNullable(lastRoute);
    }

    private static Optional<List<Position>> plan(Situation turn, Position to) {
        if (turn.entity().speed() == null) {
            return Optional.empty();
        }
        return Pathfinder.path(turn.areaView(), turn.entity().id(), to);
    }

    /** Whether {@code stairs} are close enough for {@code traverse}. */
    public static boolean inReach(Entity self, Stairs stairs) {
        return self.position().distanceTo(stairs.position()) <= Traverse.REACH;
    }
}
