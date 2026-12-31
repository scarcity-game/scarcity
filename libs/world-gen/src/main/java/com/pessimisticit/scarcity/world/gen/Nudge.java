package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Moves a tiling's vertices near a {@link Patch}'s edge onto it before it is cut ({@link Seam}), so that what the line
 * still crosses it crosses well away from the corners: the pieces are either gone or of a fair size. A vertex nearest
 * each patch corner goes onto the corner, so that no cell reaches round it.
 */
final class Nudge {

    /** How near the line a vertex moves onto it, in cell sides. */
    private static final double REACH = 0.35;
    /** How near a patch corner a tiling's vertex moves onto it, in cell sides. */
    private static final double CORNER_REACH = 0.6;

    private final Patch patch;
    private final double side;

    Nudge(Patch patch, double side) {
        this.patch = patch;
        this.side = side;
    }

    /**
     * The tiling's polygons, its vertices near the line moved onto it: onto one of the {@code meeting} points of the
     * line, the other tiling's, where one is as near, so that both sides share it.
     */
    List<List<Position>> onto(CellGraph tiling, List<Position> meeting) {
        Patchwork patchwork = new Patchwork(IntStream.range(0, tiling.size()).mapToObj(tiling::polygon).toList(),
                tiling.bounds());
        List<Position> free = patchwork.vertices().stream()
                .filter(vertex -> !patchwork.onBox(vertex))
                .sorted(Comparator.comparingDouble(Position::x).thenComparingDouble(Position::y))
                .toList();
        patch.corners().forEach(corner -> toCorner(patchwork, free, corner));
        near(free).forEach(vertex -> toLine(patchwork, vertex, meeting));
        return patchwork.cells();
    }

    private void toCorner(Patchwork patchwork, List<Position> free, Position corner) {
        List<Position> nearest = free.stream()
                .filter(vertex -> vertex.distanceTo(corner) < CORNER_REACH * side)
                .sorted(Comparator.comparingDouble(corner::distanceTo))
                .toList();
        for (Position vertex : nearest) {
            if (vertex.equals(corner) || patchwork.move(vertex, corner, patch::flat)) {
                return;
            }
        }
    }

    /** The vertices near enough to the line to move, the nearest first. */
    private List<Position> near(List<Position> free) {
        return free.stream()
                .filter(vertex -> patch.distance(vertex) < REACH * side && !patch.onEdge(vertex))
                .sorted(Comparator.comparingDouble(patch::distance))
                .toList();
    }

    private void toLine(Patchwork patchwork, Position vertex, List<Position> meeting) {
        for (Position target : targets(vertex, meeting)) {
            if (patchwork.move(vertex, target, patch::flat)) {
                return;
            }
        }
    }

    /** Where the vertex may go, the best first: a point both sides meet at, then its foot on the line. */
    private List<Position> targets(Position vertex, List<Position> meeting) {
        List<Position> targets = new ArrayList<>();
        meeting.stream()
                .filter(point -> vertex.distanceTo(point) < REACH * side)
                .min(Comparator.comparingDouble(vertex::distanceTo))
                .ifPresent(targets::add);
        targets.add(patch.nearestEdge(vertex).nearest(vertex));
        return targets;
    }
}
