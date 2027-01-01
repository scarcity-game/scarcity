package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.gen.Layout;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * The open floor of a layout, to put things anywhere on it: on the middles of its cells they would show the tiling the
 * area was made of.
 */
final class OpenFloor {

    /** How many points of a cell are tried before the next best is taken. */
    private static final int ATTEMPTS = 12;

    private final Layout layout;
    private final List<Cell> cells;
    private final List<Bounded> walls;

    /**
     * What a point must keep.
     *
     * @param clear metres to the nearest wall, at least
     * @param apart metres to each of what is there already, at least
     */
    record Need(double clear, double apart) {
    }

    OpenFloor(Layout layout) {
        this.layout = layout;
        this.cells = layout.cells().stream().filter(cell -> cell.kind().open()).toList();
        this.walls = layout.cells().stream().filter(cell -> cell.kind() == Cell.Kind.WALL).map(Bounded::of).toList();
    }

    /** Its cells, in the layout's order. */
    List<Cell> cells() {
        return cells;
    }

    /** The one of {@code cells} that {@code point} is in, or the nearest. */
    static Cell at(Collection<Cell> cells, Position point) {
        Cell nearest = null;
        double least = Double.POSITIVE_INFINITY;
        for (Cell cell : cells) {
            double distance = cell.distanceTo(point);
            if (distance == 0.0) {
                return cell;
            }
            if (distance < least) {
                nearest = cell;
                least = distance;
            }
        }
        return Objects.requireNonNull(nearest);
    }

    /** From {@code point} to the nearest wall, in metres. */
    double clearance(Position point) {
        double least = Double.POSITIVE_INFINITY;
        for (Bounded wall : walls) {
            if (wall.within(point, least)) {
                least = Math.min(least, wall.cell().distanceTo(point));
            }
        }
        return least;
    }

    /** A point of {@code cell}, any alike, with what it needs beside {@code taken}; empty if none tried has it. */
    Optional<Position> in(Cell cell, Need need, Collection<Position> taken, RandomGenerator rng) {
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            Position point = anywhere(cell.polygon(), new Chance(rng));
            if (taken.stream().allMatch(other -> other.distanceTo(point) >= need.apart())
                    && clearance(point) >= need.clear()) {
                return Optional.of(point);
            }
        }
        return Optional.empty();
    }

    /** The layout with each of its stairs anywhere in its cell where {@code need} is kept, else on its middle. */
    Layout withStairsAnywhere(Need need, RandomGenerator rng) {
        List<Position> moved = new ArrayList<>(layout.stairs());
        for (int each = 0; each < moved.size(); each++) {
            Position middle = moved.remove(each);
            moved.add(each, in(at(cells, middle), need, moved, rng).orElse(middle));
        }
        int ups = layout.ups().size();
        return layout.withStairs(moved.subList(0, ups), moved.subList(ups, moved.size()));
    }

    /** A point of the convex {@code polygon}, all alike: in a triangle from its first corner, drawn by its area. */
    private static Position anywhere(List<Position> polygon, Chance chance) {
        Position corner = polygon.getFirst();
        List<Double> areas = new ArrayList<>();
        for (int next = 1; next < polygon.size() - 1; next++) {
            // A vertex on the line of an edge makes a triangle of no area: all but never drawn, as a weight must be.
            areas.add(Math.max(Double.MIN_VALUE, corner.cross(polygon.get(next), polygon.get(next + 1))));
        }
        int triangle = chance.categorical(areas) + 1;
        double along = Math.sqrt(chance.uniform(0.0, 1.0));
        double across = chance.uniform(0.0, 1.0);
        Position from = polygon.get(triangle);
        Position to = polygon.get(triangle + 1);
        double x = (1 - across) * from.x() + across * to.x();
        double y = (1 - across) * from.y() + across * to.y();
        return new Position((1 - along) * corner.x() + along * x, (1 - along) * corner.y() + along * y);
    }
}
