package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.LastSeen;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Shape;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * What {@code viewer} perceives (docs/actions.md, "Line of sight"): what it sees within {@code distance} metres past
 * the {@code walls}, and what it feels, close enough to touch. Only walls hide things: creatures and other obstacles
 * don't. Pure, no draws.
 */
public record Sight(Entity viewer, double distance, List<Shape.Polygon> walls) {

    /**
     * The gap, edge to edge, within which an entity is felt whatever is between. A step into something that touches the
     * mover is refused, so its controller has to know of it.
     */
    public static final double FELT = 0.1;

    /** How near a place, from its own edge, the viewer has to come to have looked there for somebody. */
    public static final double ARRIVED = 1.0;

    /** How far out from its centre, as a share of its radius, the sides of an entity are looked at: just inside them. */
    private static final double SIDE = 0.99;

    public Sight {
        walls = List.copyOf(walls);
    }

    /** Whether it perceives {@code entity}, which has a position. */
    public boolean perceives(Entity entity) {
        return feels(entity) || sees(entity);
    }

    /**
     * What the viewer remembers after a look round at game time {@code time}, having remembered {@code before}: each of
     * {@code foes}, those it perceives, is where it is now. Another stays where it was last seen until the viewer
     * has been to that place ({@link #ARRIVED}) and not found it: then it is forgotten. Seeing the place empty from afar
     * is not enough, or one that steps round a corner would be forgotten at once. Past {@link Memory#MAX_SEEN}, the oldest are.
     */
    public Memory remembered(Memory before, List<Entity> foes, double time) {
        Set<String> now = foes.stream().map(Entity::id).collect(Collectors.toSet());
        Stream<LastSeen> seen = foes.stream().map(foe -> new LastSeen(foe.id(), foe.position(), time));
        Stream<LastSeen> old = before.lastSeen().stream()
                .filter(last -> !now.contains(last.entity()) && !searched(last.position()));
        return new Memory(Stream.concat(seen, old)
                .sorted(Comparator.comparingDouble(LastSeen::time).reversed().thenComparing(LastSeen::entity))
                .limit(Memory.MAX_SEEN).toList(), before.mind());
    }

    private boolean searched(Position place) {
        return viewer.position().distanceTo(place) - radius(viewer) <= ARRIVED && clear(place);
    }

    /** Whether it sees the point {@code place}. */
    public boolean sees(Position place) {
        return viewer.position().distanceTo(place) <= distance && clear(place);
    }

    /**
     * Whether it perceives {@code cell}: a line from its centre reaches the cell's middle, a corner or the middle of an
     * edge without crossing another wall, or the cell is close enough to feel. The faces of a wall are seen, not what
     * is behind them.
     */
    public boolean perceives(Cell cell) {
        double away = cell.distanceTo(viewer.position());
        if (away - radius(viewer) <= FELT) {
            return true;
        }
        if (away > distance) {
            return false;
        }
        Sight past = new Sight(viewer, distance, walls.stream()
                .filter(wall -> !wall.vertices().equals(cell.polygon())).toList());
        List<Position> corners = cell.polygon();
        Position middle = cell.position();
        return past.sees(middle) || IntStream.range(0, corners.size()).anyMatch(corner -> {
            Position from = inside(corners.get(corner), middle);
            Position to = inside(corners.get((corner + 1) % corners.size()), middle);
            return past.sees(from) || past.sees(new Position((from.x() + to.x()) / 2, (from.y() + to.y()) / 2));
        });
    }

    /** {@code edge}, a point on a cell's outline, moved just inside it: on the line, it touches the cell's neighbours. */
    private static Position inside(Position edge, Position middle) {
        return new Position(middle.x() + SIDE * (edge.x() - middle.x()), middle.y() + SIDE * (edge.y() - middle.y()));
    }

    private boolean feels(Entity entity) {
        return viewer.position().distanceTo(entity.position()) - radius(viewer) - radius(entity) <= FELT;
    }

    /** Whether a line from its centre reaches {@code entity}'s centre, or either of its sides as seen from there. */
    private boolean sees(Entity entity) {
        Position from = viewer.position();
        Position centre = entity.position();
        double away = from.distanceTo(centre);
        if (away > distance) {
            return false;
        }
        if (sees(centre)) {
            return true;
        }
        double side = SIDE * radius(entity) / away;
        double acrossX = -(centre.y() - from.y()) * side;
        double acrossY = (centre.x() - from.x()) * side;
        return side > 0.0 && (clear(new Position(centre.x() + acrossX, centre.y() + acrossY))
                || clear(new Position(centre.x() - acrossX, centre.y() - acrossY)));
    }

    /** Whether no wall is met before {@code to}. */
    private boolean clear(Position to) {
        Position from = viewer.position();
        double dx = to.x() - from.x();
        double dy = to.y() - from.y();
        return walls.stream().noneMatch(wall -> wall.contact(from, dx, dy, 0.0) < 1.0);
    }

    private static double radius(Entity entity) {
        return entity.radius() == null ? 0.0 : entity.radius();
    }
}
