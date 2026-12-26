package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Polygons filed by the squares of a grid their bounding boxes cover, so a test asks about the few
 * near a point instead of every polygon of a level (#441). It only narrows the search: what is
 * near is decided by the test, on the polygons this returns.
 */
final class Buckets {

    private final double size;
    private final Map<Long, List<List<Position>>> squares = new HashMap<>();

    Buckets(Collection<List<Position>> polygons, double size) {
        this.size = size;
        for (List<Position> polygon : polygons) {
            double x0 = Double.POSITIVE_INFINITY;
            double y0 = Double.POSITIVE_INFINITY;
            double x1 = Double.NEGATIVE_INFINITY;
            double y1 = Double.NEGATIVE_INFINITY;
            for (Position v : polygon) {
                x0 = Math.min(x0, v.x());
                y0 = Math.min(y0, v.y());
                x1 = Math.max(x1, v.x());
                y1 = Math.max(y1, v.y());
            }
            for (long c = square(x0); c <= square(x1); c++) {
                for (long r = square(y0); r <= square(y1); r++) {
                    squares.computeIfAbsent(key(c, r), unused -> new ArrayList<>()).add(polygon);
                }
            }
        }
    }

    /**
     * Every polygon whose bounding box comes within {@code reach} of {@code position}, and maybe a few more, each once.
     */
    List<List<Position>> near(Position position, double reach) {
        Set<List<Position>> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        List<List<Position>> near = new ArrayList<>();
        for (long c = square(position.x() - reach); c <= square(position.x() + reach); c++) {
            for (long r = square(position.y() - reach); r <= square(position.y() + reach); r++) {
                for (List<Position> polygon : squares.getOrDefault(key(c, r), List.of())) {
                    if (seen.add(polygon)) {
                        near.add(polygon);
                    }
                }
            }
        }
        return near;
    }

    private long square(double coordinate) {
        return (long) Math.floor(coordinate / size);
    }

    private static long key(long column, long row) {
        return (column << 32) ^ (row & 0xffffffffL);
    }
}
