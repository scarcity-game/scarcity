package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.seed.GeneratedAreas.GeneratedArea;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** The outlines that the walls of an area take from the cells they name. */
record WallOutlines(Map<String, List<Position>> byCell) {

    WallOutlines(GeneratedArea generated) {
        this(generated.cells().stream().collect(Collectors.toMap(Cell::id, Cell::polygon)));
    }

    List<Position> of(Entity wall) {
        return byCell.get(wall.cell());
    }
}
