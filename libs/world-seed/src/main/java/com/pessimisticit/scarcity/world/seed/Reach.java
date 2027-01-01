package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.Layout;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Where one can go from a layout's first stairs up, by the rule a way is planned with (docs/areas.md, "Cells"). */
final class Reach {

    private final Map<String, Cell> cells;
    private final Cell start;
    private final List<Cell> open;
    private final List<Bounded> bounded;

    Reach(Layout layout) {
        this.cells = new HashMap<>();
        layout.cells().forEach(cell -> cells.put(cell.id(), cell));
        this.open = new OpenFloor(layout).cells();
        this.start = OpenFloor.at(open, layout.up());
        this.bounded = open.stream().map(Bounded::of).toList();
    }

    /** The ids of the open cells a mover of {@code radius} is kept out of by a solid piece {@code at} there. */
    Set<String> shutBy(Position at, double pieceRadius, double radius) {
        double reach = pieceRadius + radius + Furnishing.SPARE;
        return bounded.stream().filter(each -> each.within(at, reach) && each.cell().distanceTo(at) <= reach)
                .map(each -> each.cell().id()).collect(Collectors.toSet());
    }

    /**
     * Whether a solid piece {@code at} there shuts no way to a mover of {@code radius}: every other cell stays in
     * reach, and so is each of {@code targets}.
     */
    boolean passes(Position at, double pieceRadius, double radius, List<Position> targets) {
        Set<String> shut = shutBy(at, pieceRadius, radius);
        Set<String> wanted = cells(radius, Set.of());
        wanted.removeAll(shut);
        Set<String> reached = cells(radius, shut);
        return reached.containsAll(wanted)
                && targets.stream().allMatch(target -> reached.contains(OpenFloor.at(open, target).id()));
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
