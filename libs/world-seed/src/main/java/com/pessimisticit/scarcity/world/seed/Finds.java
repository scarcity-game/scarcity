package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.gen.Layout;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.rules.DungeonBranch;
import com.pessimisticit.scarcity.world.model.rules.Promise;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * The items lying on the floor of an area as it is made (#1627): each find in a stash of its own, anywhere on
 * the floor that a character can walk to from the stairs up. A layout's spawns won't do: a few are out of reach
 * (#1606), and they are only part of the floor. Every draw is unlogged.
 *
 * @param spawnTable what they are drawn from
 * @param depth      the area's
 */
record Finds(SpawnTable spawnTable, int depth, List<Promise> promises) {

    Finds {
        promises = List.copyOf(promises);
    }

    /** The least distance between a find and any stairs, or another find, in metres. */
    static final double APART = 1.0;

    /** Where a find lies: a character can stand on it. */
    private static final OpenFloor.Need NEED = new OpenFloor.Need(GeneratedAreas.PASSER_RADIUS, APART);

    /**
     * The finds of the area laid out as {@code layout} in {@code box} ({@link #scatter}), none in an altar's patch
     * ({@code altarSite}, null without one), then at the branch's bottom
     * its prize or its hoard, where the generator put stairs down: the farthest from the first stairs up.
     */
    List<FilledStash> lie(AreaShape.Box box, Layout layout, AltarSite altarSite, RandomGenerator rng) {
        List<FilledStash> finds = new ArrayList<>(scatter(box, layout, altarSite, rng));
        DungeonBranch branch = spawnTable.dungeonBranch();
        List<Item> treasure = new ArrayList<>();
        if (branch.isBottom(depth)) {
            if (branch.prize() != null) {
                treasure.add(new ItemTemplate(branch.prize()).make(rng));
            }
            treasure.addAll(spawnTable.hoard(rng, depth));
        }
        if (!treasure.isEmpty()) {
            finds.add(FilledStash.at(layout.down(),
                    treasure.stream().map(item -> item.<Item>withId(ResourceKind.ITEM.newId(rng))).toList()));
        }
        return finds;
    }

    /**
     * The finds of the area laid out as {@code layout} in {@code box}: how many, as {@link Population#count}, and
     * those promised first beside them ({@link SpawnTable#promised}); then for each the item
     * ({@link SpawnTable#find}), its id, and its spot, any of the free ones alike. None once there is no spot left.
     * The stashes have no ids.
     */
    private List<FilledStash> scatter(AreaShape.Box box, Layout layout, AltarSite altarSite, RandomGenerator rng) {
        if (spawnTable.dungeonBranch().finds().isEmpty()) {
            return List.of();
        }
        int count = promises.size() + Population.count(box, spawnTable.dungeonBranch().squareMetresPerFind(), rng);
        OpenFloor openFloor = new OpenFloor(layout);
        List<Cell> spots = spots(layout);
        if (altarSite != null) {
            spots.removeIf(cell -> altarSite.patch().covers(cell.position()));
        }
        List<Position> taken = new ArrayList<>(layout.stairs());
        Chance chance = new Chance(rng);
        List<FilledStash> finds = new ArrayList<>();
        while (finds.size() < count && !spots.isEmpty()) {
            Item item = (finds.size() < promises.size() ? spawnTable.promised(rng, depth, promises.get(finds.size()))
                    : spawnTable.find(rng, depth)).withId(ResourceKind.ITEM.newId(rng));
            Cell cell = spots.get(chance.index(spots.size()));
            Position spot = openFloor.in(cell, NEED, taken, rng).orElse(cell.position());
            taken.add(spot);
            finds.add(FilledStash.at(spot, List.of(item)));
            spots.removeIf(other -> other.position().distanceTo(spot) < APART);
        }
        return finds;
    }

    /** The cells in reach whose middles are {@link #APART} from every stairs, in the layout's order. */
    private static List<Cell> spots(Layout layout) {
        Set<String> reached = new Reach(layout).cells(GeneratedAreas.PASSER_RADIUS, Set.of());
        List<Cell> spots = new ArrayList<>();
        for (Cell cell : layout.cells()) {
            Position middle = cell.position();
            if (reached.contains(cell.id())
                    && layout.stairs().stream().allMatch(stairs -> middle.distanceTo(stairs) >= APART)) {
                spots.add(cell);
            }
        }
        return spots;
    }
}
