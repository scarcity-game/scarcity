package com.pessimisticit.scarcity.world.model;

import java.util.Map;

/** The cells, by id, that the walls of an area name and take their shapes from (docs/areas.md, "Walls"). */
public record WallCells(Map<String, Cell> cells) {

    /**
     * {@code entity}, resolved against the cell it names ({@link Entity#resolve}); itself when it names none.
     *
     * @throws IllegalArgumentException if it names a cell that isn't among them
     */
    public Entity resolve(Entity entity) {
        if (entity.cell() == null) {
            return entity;
        }
        Cell cell = cells.get(entity.cell());
        if (cell == null) {
            throw new IllegalArgumentException(
                    "cell: " + entity.id() + " names " + entity.cell() + ", not in the view");
        }
        return entity.resolve(cell);
    }
}
