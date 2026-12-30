package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.Layout;
import com.pessimisticit.scarcity.world.model.Cell;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Where one can go from a layout's first stairs up, by the rule a way is planned with (docs/areas.md, "Cells"). */
final class Reach {

    private final Map<String, Cell> cells;
    private final Cell start;

    Reach(Layout layout) {
        this.cells = new HashMap<>();
        layout.cells().forEach(cell -> cells.put(cell.id(), cell));
        this.start = OpenFloor.at(new OpenFloor(layout).cells(), layout.up());
    }

    /** The ids of the cells a mover of {@code radius} can go to without entering one of {@code shut}. */
    Set<String> cells(double radius, Set<String> shut) {
        Set<String> reached = new HashSet<>(Set.of(start.id()));
        Deque<Cell> queue = new ArrayDeque<>(List.of(start));
        while (!queue.isEmpty()) {
            for (Cell.Neighbour neighbour : queue.remove().neighbours()) {
                if (neighbour.width() == null || neighbour.width() < 2 * radius || shut.contains(neighbour.cell())) {
                    continue;
                }
                Cell next = cells.get(neighbour.cell());
                if (next.clearance() >= radius && reached.add(next.id())) {
                    queue.add(next);
                }
            }
        }
        return reached;
    }
}
