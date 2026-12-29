package com.pessimisticit.scarcity.pathfinding;

import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.ConvexOutline;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Segment;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * An area's floor cells as arrays (docs/areas.md, "Cells"): cell {@code i} is the {@code i}th
 * floor cell by id, with its polygon, centroid and {@code clearance}, and its openings, one per
 * edge shared with another floor cell: that cell, the edge's {@code width}, and its ends as seen
 * crossing out of {@code i} (the edges are counter-clockwise, so the edge's end is on the left).
 * The openings of cell {@code i} are {@code first[i]} to {@code first[i + 1] - 1}. Also what a
 * path must keep clear of: the solid cells, and the floor's edges where the tiling ends.
 */
final class FloorGraph {

    /** A link from one floor cell to another, with its width and the edge's endpoints. */
    private record Link(int to, double width, Position left, Position right) {}

    private final List<List<Position>> polygons;
    private final List<Position> centroids;
    private final double[] clearance;
    private final int[] first;
    private final int[] to;
    private final double[] width;
    private final Position[] left;
    private final Position[] right;
    private final List<List<Position>> solids;
    private final Buckets buckets;

    FloorGraph(Map<String, Cell> cells) {
        polygons = new ArrayList<>();
        centroids = new ArrayList<>();
        solids = new ArrayList<>();
        Map<String, Integer> index = new HashMap<>();
        for (Cell cell : cells.values()) {
            if (cell.kind().open()) {
                index.put(cell.id(), polygons.size());
                polygons.add(cell.polygon());
                centroids.add(cell.position());
            } else {
                solids.add(cell.polygon());
            }
        }
        int count = polygons.size();
        clearance = new double[count];
        first = new int[count + 1];
        List<Link> links = new ArrayList<>();
        for (Cell cell : cells.values()) {
            Integer i = index.get(cell.id());
            if (i == null) {
                continue;
            }
            clearance[i] = cell.clearance();
            first[i] = links.size();
            openings(cell, index, links);
        }
        first[count] = links.size();
        to = new int[links.size()];
        width = new double[links.size()];
        left = new Position[links.size()];
        right = new Position[links.size()];
        for (int i = 0; i < links.size(); i++) {
            Link link = links.get(i);
            to[i] = link.to();
            width[i] = link.width();
            left[i] = link.left();
            right[i] = link.right();
        }
        buckets = new Buckets(polygons);
    }

    private void openings(Cell cell, Map<String, Integer> index, List<Link> links) {
        ConvexOutline outline = new ConvexOutline(cell.polygon());
        for (int k = 0; k < cell.neighbours().size(); k++) {
            Cell.Neighbour across = cell.neighbours().get(k);
            Segment edge = outline.edge(k);
            Integer j = across.cell() == null ? null : index.get(across.cell());
            if (across.cell() == null) {
                solids.add(List.of(edge.from(), edge.to()));
            } else if (j != null && across.width() != null) {
                links.add(new Link(j, across.width(), edge.to(), edge.from()));
            }
        }
    }

    int size() {
        return polygons.size();
    }

    List<Position> polygon(int cell) {
        return polygons.get(cell);
    }

    Position centroid(int cell) {
        return centroids.get(cell);
    }

    double clearance(int cell) {
        return clearance[cell];
    }

    /** The first opening out of {@code cell}. */
    int firstLink(int cell) {
        return first[cell];
    }

    /** One past the last opening out of {@code cell}. */
    int endLink(int cell) {
        return first[cell + 1];
    }

    /** The cell the opening {@code link} leads into. */
    int neighbour(int link) {
        return to[link];
    }

    double width(int link) {
        return width[link];
    }

    /** The end of the edge of {@code link} on the left, as crossed. */
    Position left(int link) {
        return left[link];
    }

    Position right(int link) {
        return right[link];
    }

    /** The polygons of the solid cells, by id, then each edge where the tiling ends next to floor (two points). */
    List<List<Position>> solids() {
        return solids;
    }

    /** The floor cell that holds {@code position}; failing that, the nearest one; -1 when there is no floor. */
    int locate(Position position) {
        int holding = containing(position);
        if (holding >= 0) {
            return holding;
        }
        int nearest = -1;
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < size(); i++) {
            double dist = distance(polygons.get(i), position);
            if (dist < best) {
                best = dist;
                nearest = i;
            }
        }
        return nearest;
    }

    /** The floor cell that holds {@code position}, or -1. */
    int containing(Position position) {
        for (int i : buckets.near(position)) {
            if (distance(polygons.get(i), position) == 0.0) {
                return i;
            }
        }
        return -1;
    }

    /** 0 inside the convex counter-clockwise {@code polygon} or on its edge, else the distance to it. */
    static double distance(List<Position> polygon, Position position) {
        boolean inside = true;
        double best = Double.POSITIVE_INFINITY;
        ConvexOutline outline = new ConvexOutline(polygon);
        for (int k = 0; k < polygon.size(); k++) {
            Segment edge = outline.edge(k);
            if (edge.from().cross(edge.to(), position) < 0.0) {
                inside = false;
            }
            best = Math.min(best, edge.hypotDistance(position));
        }
        return inside ? 0.0 : best;
    }
}
