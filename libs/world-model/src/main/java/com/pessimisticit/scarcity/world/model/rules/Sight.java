package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.ConvexOutline;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.LastSeen;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Shape;
import com.pessimisticit.scarcity.world.model.Sweep;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * What {@code viewer} perceives (docs/actions.md, "Line of sight"): what it sees within {@code distance} metres past
 * the {@code walls}, and what it feels, close enough to touch. Only walls and what else hides things
 * ({@link Entity#hides}) do: creatures and other obstacles don't. Pure, no draws.
 */
public final class Sight {

    /**
     * The gap, edge to edge, within which an entity is felt whatever is between. A step into something that touches the
     * mover is refused, so its controller has to know of it.
     */
    public static final double FELT = 0.1;

    /** How near a place, from its own edge, the viewer has to come to have looked there for somebody. */
    public static final double ARRIVED = 1.0;

    /**
     * How far out from its centre, as a share of its radius, the sides of an entity are looked at: just inside them.
     */
    private static final double SIDE = 0.99;

    private final Entity viewer;
    private final double distance;
    /** Nearest first: what hides a place is most often near the viewer. */
    private final List<Blocker> blockers;

    public Sight(Entity viewer, double distance, List<Shape.Polygon> walls) {
        this.viewer = viewer;
        this.distance = distance;
        Position from = viewer.position();
        this.blockers = walls.stream().map(Blocker::new)
                .sorted(Comparator.comparingDouble(blocker -> blocker.centre().distanceTo(from) - blocker.radius()))
                .toList();
    }

    /** What {@code viewer} perceives in {@code areaView} as it is now, as far as it sees at the area's time. */
    public static Sight of(Entity viewer, AreaView areaView) {
        double vision = viewer.vision() == null ? Double.POSITIVE_INFINITY
                : viewer.changed(Capacity.VISION, viewer.vision(), areaView.time());
        return new Sight(viewer, vision, areaView.entities().values().stream()
                .map(Entity::hides).filter(Objects::nonNull).toList());
    }

    /** A wall, and a circle round it, which most lines miss. */
    private record Blocker(Shape.Polygon wall, Position centre, double radius) {

        Blocker(Shape.Polygon wall) {
            this(wall, middle(wall.boundingBox()));
        }

        private Blocker(Shape.Polygon wall, Position centre) {
            this(wall, centre, wall.vertices().stream().mapToDouble(centre::distanceTo).max().orElseThrow());
        }

        private static Position middle(Shape.BoundingBox box) {
            return new Position((box.minX() + box.maxX()) / 2, (box.minY() + box.maxY()) / 2);
        }

        /** Whether it is met on the way from {@code from} by ({@code dx}, {@code dy}), before the end. */
        boolean stops(Position from, double dx, double dy) {
            double toX = centre.x() - from.x();
            double toY = centre.y() - from.y();
            double length = dx * dx + dy * dy;
            double along = length == 0.0 ? 0.0 : Math.clamp((toX * dx + toY * dy) / length, 0.0, 1.0);
            return Math.hypot(toX - along * dx, toY - along * dy) <= radius + Sweep.TOUCH
                    && wall.contact(from, dx, dy, 0.0) < 1.0;
        }
    }

    public Entity viewer() {
        return viewer;
    }

    /** Whether it perceives {@code entity}, which has a position. */
    public boolean perceives(Entity entity) {
        return feels(entity) || sees(entity);
    }

    /**
     * What the viewer remembers after a look round at game time {@code time}, having remembered {@code before}: each of
     * {@code foes}, those it perceives, is where it is now. Another stays where it was last seen until the viewer
     * has been to that place ({@link #ARRIVED}) and not found it: then it is forgotten. Seeing the place empty from
     * afar is not enough, or one that steps round a corner would be forgotten at once. Past {@link Memory#MAX_SEEN},
     * the oldest are. It keeps what it heard, but for the old ({@link Memory#heardBy}).
     */
    public Memory remembered(Memory before, List<Entity> foes, double time) {
        Set<String> now = foes.stream().map(Entity::id).collect(Collectors.toSet());
        Stream<LastSeen> seen = foes.stream().map(foe -> new LastSeen(foe.id(), foe.position(), time));
        Stream<LastSeen> old = before.lastSeen().stream()
                .filter(last -> !now.contains(last.entity()) && !searched(last.position()));
        return new Memory(Stream.concat(seen, old)
                .sorted(Comparator.comparingDouble(LastSeen::time).reversed().thenComparing(LastSeen::entity))
                .limit(Memory.MAX_SEEN).toList(), before.heardBy(time), before.mind());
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
     * is behind them. Rock, which touches no floor, is always behind a wall.
     */
    public boolean perceives(Cell cell) {
        if (cell.kind() == Cell.Kind.ROCK) {
            return false;
        }
        double away = cell.distanceTo(viewer.position());
        return away - radius(viewer) <= FELT || away <= distance && seesOutline(cell.polygon(), cell.position());
    }

    /** Whether it sees {@code wall}, an entity with an outline of its own: its faces, as those of a wall's cell. */
    public boolean seesFaces(Entity wall) {
        return new ConvexOutline(wall.polygon()).distance(viewer.position()) <= distance
                && seesOutline(wall.polygon(), wall.position());
    }

    private boolean seesOutline(List<Position> corners, Position middle) {
        return clear(middle, corners) || IntStream.range(0, corners.size()).anyMatch(corner -> {
            Position one = inside(corners.get(corner), middle);
            Position next = inside(corners.get((corner + 1) % corners.size()), middle);
            return clear(one, corners)
                    || clear(new Position((one.x() + next.x()) / 2, (one.y() + next.y()) / 2), corners);
        });
    }

    /** Whether {@code cell} stands on the line from the viewer's centre to {@code entity}'s. */
    public boolean between(Cell cell, Entity entity) {
        Position from = viewer.position();
        Position to = entity.position();
        return cell.shape().contact(from, to.x() - from.x(), to.y() - from.y(), 0.0) <= 1.0;
    }

    /**
     * {@code edge}, a point on a cell's outline, moved just inside it: on the line, it touches the cell's neighbours.
     */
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
        Shape.Polygon outline = entity.cell() == null ? entity.hides() : null;
        List<Position> own = outline == null ? List.of() : outline.vertices();
        if (clear(centre, own)) {
            return true;
        }
        double side = SIDE * radius(entity) / away;
        double acrossX = -(centre.y() - from.y()) * side;
        double acrossY = (centre.x() - from.x()) * side;
        return side > 0.0 && (clear(new Position(centre.x() + acrossX, centre.y() + acrossY), own)
                || clear(new Position(centre.x() - acrossX, centre.y() - acrossY), own));
    }

    private boolean clear(Position to) {
        return clear(to, List.of());
    }

    /** Whether no wall but {@code own}, the one looked at, is met before {@code to}. */
    private boolean clear(Position to, List<Position> own) {
        Position from = viewer.position();
        double dx = to.x() - from.x();
        double dy = to.y() - from.y();
        for (Blocker blocker : blockers) {
            if (blocker.stops(from, dx, dy) && !blocker.wall().vertices().equals(own)) {
                return false;
            }
        }
        return true;
    }

    private static double radius(Entity entity) {
        return entity.radius() == null ? 0.0 : entity.radius();
    }
}
