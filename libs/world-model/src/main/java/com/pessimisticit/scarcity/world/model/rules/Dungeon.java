package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Content;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.GameSeed;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.Stream;

/**
 * The dungeon a game goes down (docs/areas.md, "Wings"): its {@code main} branch, whose areas have the entrances
 * ({@link DungeonBranch#wingEntrances}), and the {@code wings} that may lie behind them.
 */
public record Dungeon(SpawnTable main, List<SpawnTable> wings) {

    public Dungeon {
        wings = List.copyOf(wings);
    }

    /** The content's: its main dungeon, and every other branch a wing. */
    public static Dungeon standard() {
        return new Dungeon(SpawnTable.of(SpawnTable.DUNGEON), Content.get().branches().stream()
                .map(DungeonBranch::name).filter(name -> !name.equals(SpawnTable.DUNGEON)).map(SpawnTable::of)
                .toList());
    }

    /**
     * The branch called {@code name}; null: the main one, as in an area made before areas said.
     *
     * @throws IllegalArgumentException if there is none
     */
    public SpawnTable branch(String name) {
        return name == null ? main : Stream.concat(Stream.of(main), wings.stream())
                .filter(table -> table.dungeonBranch().name().equals(name)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("branch: there is no " + name));
    }

    /**
     * The wings entered from the main area at {@code depth}, in the game made from {@code seed}: always the same ones,
     * and no wing twice in a game. Fewer than the entrances there when no more fit, and none without a seed.
     */
    public List<DungeonBranch> wingsFrom(int depth, GameSeed seed) {
        return seed == null ? List.of() : plan(seed).getOrDefault(depth, List.of());
    }

    /**
     * What the main area at {@code depth} is promised to have, in the game made from {@code seed}: always the same, and
     * each {@link Promise} at one of the depths the branch says. None without a seed.
     */
    public List<Promise> promises(int depth, GameSeed seed) {
        List<Integer> depths = main.dungeonBranch().promisedDepths();
        if (seed == null || depths.isEmpty()) {
            return List.of();
        }
        Draws draws = new Draws(new SplittableRandom(seed.value()).split());
        List<Promise> promises = new ArrayList<>();
        for (Promise promise : Promise.values()) {
            if (depths.get((int) draws.uniform(0.0, depths.size()).value()) == depth) {
                promises.add(promise);
            }
        }
        return promises;
    }

    /** The wings behind the entrances at each depth, drawn for those depths first that the fewest wings fit. */
    private Map<Integer, List<DungeonBranch>> plan(GameSeed seed) {
        Draws draws = new Draws(new SplittableRandom(seed.value()));
        List<DungeonBranch> left = new ArrayList<>(wings.stream().map(SpawnTable::dungeonBranch).toList());
        Map<Integer, Integer> entrances = main.dungeonBranch().wingEntrances();
        List<Integer> pickiestFirst = entrances.keySet().stream()
                .sorted(Comparator.<Integer>comparingLong(depth -> fitting(wings.stream()
                        .map(SpawnTable::dungeonBranch).toList(), depth).size()).thenComparing(depth -> depth))
                .toList();
        Map<Integer, List<DungeonBranch>> plan = new LinkedHashMap<>();
        for (int depth : pickiestFirst) {
            List<DungeonBranch> fitting = fitting(left, depth);
            List<DungeonBranch> drawn = new ArrayList<>();
            while (drawn.size() < entrances.get(depth) && !fitting.isEmpty()) {
                drawn.add(fitting.remove((int) draws.uniform(0.0, fitting.size()).value()));
            }
            left.removeAll(drawn);
            plan.put(depth, drawn);
        }
        return plan;
    }

    private static List<DungeonBranch> fitting(List<DungeonBranch> wings, int depth) {
        return new ArrayList<>(wings.stream().filter(wing -> wing.enteredFrom(depth)).toList());
    }
}
