package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.gen.Layout;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * The items lying on the floor of a level as it is made (#1627): each find in a stash of its own, on the middle of a
 * floor cell that a character can walk to from the stairs up. A layout's spawns won't do: a few are out of reach
 * (#1606), and they are only part of the floor. Every draw is unlogged.
 *
 * @param spawnTable what they are drawn from
 * @param depth      the level's
 */
record Finds(SpawnTable spawnTable, int depth) {

    /** The least distance between a find and either stairs, or another find, in metres. */
    static final double APART = 1.0;

    /** How far apart, in metres, the two ways of computing one cell's centroid may put it. */
    private static final double SAME = 1e-6;

    /**
     * The finds of the level laid out as {@code layout} in {@code box}: how many, as
     * {@link Population#count}, then for each the item ({@link SpawnTable#find}), its id, and its spot, any of the free
     * ones alike. None once there is no spot left. The stashes have no ids.
     */
    List<FilledStash> scatter(LevelShape.Box box, Layout layout, RandomGenerator rng) {
        if (spawnTable.dungeonBranch().finds().isEmpty()) {
            return List.of();
        }
        int count = Population.count(box, spawnTable.dungeonBranch().squareMetresPerFind(), rng);
        List<Position> spots = spots(layout);
        Chance chance = new Chance(rng);
        List<FilledStash> finds = new ArrayList<>();
        while (finds.size() < count && !spots.isEmpty()) {
            Item item = spawnTable.find(rng, depth).withId(Ids.newId(ResourceKind.ITEM, rng));
            Position spot = spots.get(chance.index(spots.size()));
            finds.add(FilledStash.at(spot, List.of(item)));
            spots.removeIf(other -> other.distanceTo(spot) < APART);
        }
        return finds;
    }

    /** The middles of the cells in reach that are {@link #APART} from both stairs, in the layout's order. */
    private static List<Position> spots(Layout layout) {
        Set<String> reached = reached(layout);
        List<Position> spots = new ArrayList<>();
        for (Cell cell : layout.cells()) {
            Position middle = cell.position();
            if (reached.contains(cell.id()) && middle.distanceTo(layout.up()) >= APART
                    && middle.distanceTo(layout.down()) >= APART) {
                spots.add(middle);
            }
        }
        return spots;
    }

    /**
     * The ids of the cells a character, no wider than {@link Levels#PASSER_RADIUS}, can go to from the stairs up, by the
     * rule its way is planned with (docs/areas.md, "Cells").
     */
    private static Set<String> reached(Layout layout) {
        Map<String, Cell> cells = new HashMap<>();
        layout.cells().forEach(cell -> cells.put(cell.id(), cell));
        Cell up = layout.cells().stream().filter(cell -> cell.position().distanceTo(layout.up()) < SAME).findFirst()
                .orElseThrow();
        Set<String> reached = new HashSet<>(Set.of(up.id()));
        Deque<Cell> queue = new ArrayDeque<>(List.of(up));
        while (!queue.isEmpty()) {
            for (Cell.Neighbour neighbour : queue.remove().neighbours()) {
                if (neighbour.width() == null || neighbour.width() < 2 * Levels.PASSER_RADIUS) {
                    continue;
                }
                Cell next = cells.get(neighbour.cell());
                if (next.clearance() >= Levels.PASSER_RADIUS && reached.add(next.id())) {
                    queue.add(next);
                }
            }
        }
        return reached;
    }
}
