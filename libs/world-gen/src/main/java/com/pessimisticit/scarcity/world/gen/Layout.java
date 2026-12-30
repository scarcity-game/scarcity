package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Material;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.mesh.CellMesh;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * A generated area (#234): its {@code walls} (outlines: {@code wall} entities without ids, a
 * material or a mass; {@link #cellWalls(Material)} makes those of an area), its
 * {@code cells}, the tessellation's cells with their kinds, neighbours, {@code clearance} and
 * {@code width}s ({@link #cellMesh()}),
 * the ids of the {@code outer} cells, those on the area's edge (its {@link Outline}, or its box),
 * its {@code openCells} (each a convex, counter-clockwise polygon; not stored in the area, for tests
 * and placement), where the stairs up ({@code ups}) and down ({@code downs}) go, at least one of
 * each, the other room cells' centroids as {@code spawns}.
 */
public record Layout(
        List<Entity> walls,
        List<Cell> cells,
        List<String> outer,
        List<List<Position>> openCells,
        List<Position> ups,
        List<Position> downs,
        List<Position> spawns) {

    public Layout {
        walls = List.copyOf(walls);
        cells = List.copyOf(cells);
        outer = List.copyOf(outer);
        openCells = openCells.stream().map(List::copyOf).toList();
        ups = List.copyOf(ups);
        downs = List.copyOf(downs);
        spawns = List.copyOf(spawns);
    }

    /** Where the first stairs up go. */
    public Position up() {
        return ups.getFirst();
    }

    /** Where the first stairs down go. */
    public Position down() {
        return downs.getFirst();
    }

    /** The same layout with its stairs at {@code newUps} and {@code newDowns}. */
    public Layout withStairs(List<Position> newUps, List<Position> newDowns) {
        return new Layout(walls, cells, outer, openCells, newUps, newDowns, spawns);
    }

    /** Where all the stairs go, up and down. */
    public List<Position> stairs() {
        return Stream.concat(ups.stream(), downs.stream()).toList();
    }

    /** The cells as a mesh, with the {@code clearance} and {@code width} they were generated with. */
    public CellMesh cellMesh() {
        return CellMesh.of(cells);
    }

    /**
     * One wall of {@code material} per {@code wall} cell, each naming its cell and with no polygon
     * of its own, in cell id order (docs/areas.md, "Walls").
     */
    public List<Entity> cellWalls(Material material) {
        return cellWalls(material, material);
    }

    /**
     * One wall per {@code wall} cell, of {@code material}, but those on the area's edge
     * ({@link #outer()}) of {@code edge}: the marker that the area ends there (#387).
     */
    public List<Entity> cellWalls(Material material, Material edge) {
        Set<String> rim = new HashSet<>(outer);
        return cells.stream().filter(cell -> cell.kind() == Cell.Kind.WALL)
                .map(cell -> (rim.contains(cell.id()) ? edge : material).wall(cell)).toList();
    }
}
