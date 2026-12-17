package com.pessimisticit.scarcity.pathfinding;

import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * An area's floor cells as arrays (docs/resources.md, "Cells"): cell {@code i} is the {@code i}th
 * floor cell by id, with its polygon, centroid and {@code clearance}, and its openings, one per
 * edge shared with another floor cell: that cell, the edge's {@code width}, and its ends as seen
 * crossing out of {@code i} (the edges are counter-clockwise, so the edge's end is on the left).
 * The openings of cell {@code i} are {@code first[i]} to {@code first[i + 1] - 1}. Also what a
 * path must keep clear of: the solid cells, and the floor's edges where the tiling ends.
 */
final class FloorGraph {

    final List<List<Position>> polygons;
    final List<Position> centroids;
    final double[] clearance;
    final int[] first;
    final int[] to;
    final double[] width;
    final Position[] left;
    final Position[] right;
    /** A link from one floor cell to another, with its width and the edge's endpoints. */
    private record Link(int to, double width, Position left, Position right) {}

    /** The polygons of the solid cells, by id, then each edge where the tiling ends next to floor (two points). */
    final List<List<Position>> solids;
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
        to = links.stream().mapToInt(Link::to).toArray();
        width = links.stream().mapToDouble(Link::width).toArray();
        left = links.stream().map(Link::left).toArray(Position[]::new);
        right = links.stream().map(Link::right).toArray(Position[]::new);
        buckets = new Buckets(polygons);
    }

    private void openings(Cell cell, Map<String, Integer> index, List<Link> links) {
        List<Position> polygon = cell.polygon();
        for (int k = 0; k < polygon.size(); k++) {
            Cell.Neighbour across = cell.neighbours().get(k);
            Position start = polygon.get(k);
            Position end = polygon.get((k + 1) % polygon.size());
            Integer j = across.cell() == null ? null : index.get(across.cell());
            if (across.cell() == null) {
                solids.add(List.of(start, end));
            } else if (j != null && across.width() != null) {
                links.add(new Link(j, across.width(), end, start));
            }
        }
    }

    int size() {
        return polygons.size();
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
        for (int k = 0; k < polygon.size(); k++) {
            Position start = polygon.get(k);
            Position end = polygon.get((k + 1) % polygon.size());
            if (Geometry.cross(start, end, position) < 0.0) {
                inside = false;
            }
            best = Math.min(best, Geometry.segmentDistance(start, end, position));
        }
        return inside ? 0.0 : best;
    }
}
