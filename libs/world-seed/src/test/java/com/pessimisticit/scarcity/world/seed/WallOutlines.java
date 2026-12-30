package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** The outlines that the walls of a level take from the cells they name. */
record WallOutlines(Map<String, List<Position>> byCell) {

    WallOutlines(Levels.Level level) {
        this(level.cells().stream().collect(Collectors.toMap(Cell::id, Cell::polygon)));
    }

    List<Position> of(Entity wall) {
        return byCell.get(wall.cell());
    }
}
