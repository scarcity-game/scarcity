package com.pessimisticit.scarcity.diver;

import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.pathfinding.Pathfinder;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Traverse;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

/**
 * The stairs down the diver has the shortest way to in the turn's area, and the way there, from the entities the
 * turn's {@link Situation} carries, found and planned once per turn (every choice plans before the
 * draw): turns are played one at a time on one thread.
 */
@Component
public class Stairway {

    private Situation situation;
    private Stairs lastStairs;
    private List<Position> lastRoute;

    /**
     * The stairs down in the turn's area that it has the shortest way to, if there are any; with a way to none, the
     * nearest. The shortest way only gets shorter as it is walked, so it doesn't turn back halfway for other stairs, as
     * it could by the straight distance. The entrance of a wing isn't one of them: a wing ends before the bottom.
     */
    public synchronized Optional<Stairs> down(Situation turn) {
        if (turn != situation) {
            choose(turn);
            situation = turn;
        }
        return Optional.ofNullable(lastStairs);
    }

    /**
     * The waypoints from the diver to those stairs down ({@link #down}), round every wall and other obstacle
     * as they are this turn ({@link Pathfinder}), or, with none, the way there would be without the mobs that sleep in
     * it: empty when there are no stairs down or no way to
     * them. Planned once per turn, from the same entities as {@link #down}, so the first leg is
     * one {@code step} world allows.
     */
    public synchronized Optional<List<Position>> route(Situation turn) {
        down(turn);
        return Optional.ofNullable(lastRoute);
    }

    private void choose(Situation turn) {
        Position from = turn.entity().position();
        List<Stairs> nearestFirst = turn.areaView().entities().values().stream()
                .filter(entity -> entity instanceof Stairs downStairs && downStairs.leadsDown()
                        && downStairs.branch() == null)
                .map(Stairs.class::cast)
                .sorted(Comparator.comparingDouble(downStairs -> downStairs.position().distanceTo(from)))
                .toList();
        lastStairs = nearestFirst.isEmpty() ? null : nearestFirst.getFirst();
        lastRoute = null;
        double shortest = Double.POSITIVE_INFINITY;
        for (Stairs stairs : nearestFirst) {
            // No way is shorter than the straight line, so the stairs farther off than this way is long can't win.
            if (stairs.position().distanceTo(from) >= shortest) {
                return;
            }
            List<Position> way = plan(turn, stairs.position()).orElse(null);
            if (way != null && length(from, way) < shortest) {
                shortest = length(from, way);
                lastStairs = stairs;
                lastRoute = way;
            }
        }
    }

    private static double length(Position from, List<Position> way) {
        double length = 0.0;
        Position at = from;
        for (Position next : way) {
            length += at.distanceTo(next);
            at = next;
        }
        return length;
    }

    private static Optional<List<Position>> plan(Situation turn, Position to) {
        if (turn.entity().speed() == null) {
            return Optional.empty();
        }
        AreaView all = turn.areaView();
        String self = turn.entity().id();
        return new Pathfinder(all, self).path(to).or(() -> new Pathfinder(withoutSleepers(all), self).path(to));
    }

    /**
     * The area without its dormant mobs: one never gets out of the way by itself, but the noise of steps toward it
     * wakes it.
     */
    private static AreaView withoutSleepers(AreaView all) {
        Map<String, Entity> awake = new TreeMap<>(all.entities());
        awake.values().removeIf(Entity::dormant);
        return AreaView.of(all.areaId(), all.area(), awake, all.cells());
    }

    /** Whether those stairs down are close enough for {@code traverse}. */
    public boolean inReach(Situation turn) {
        Position from = turn.entity().position();
        return down(turn).filter(stairs -> from.distanceTo(stairs.position()) <= Traverse.REACH).isPresent();
    }
}
