package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Content;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.GameSeed;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.Stream;

/**
 * The dungeon a game goes down (docs/areas.md, "Wings"): its {@code main} branch, whose areas have the entrances
 * ({@link DungeonBranch#wingEntrances}), the {@code wings} that may lie behind them, those that every game has
 * ({@code everyGames}), and the {@code crafted} floors.
 */
public record Dungeon(SpawnTable main, List<SpawnTable> wings, List<SpawnTable> everyGames,
        List<SpawnTable> crafted) {

    public Dungeon {
        wings = List.copyOf(wings);
        everyGames = List.copyOf(everyGames);
        crafted = List.copyOf(crafted);
    }

    /** The content's: its main dungeon, its crafted floors, and every other branch a wing. */
    public static Dungeon standard() {
        List<DungeonBranch> others = Content.get().branches().stream()
                .filter(branch -> !branch.name().equals(SpawnTable.DUNGEON)).toList();
        return new Dungeon(SpawnTable.of(SpawnTable.DUNGEON),
                tables(others.stream().filter(branch -> !branch.crafted() && !branch.inEveryGame())),
                tables(others.stream().filter(DungeonBranch::inEveryGame)),
                tables(others.stream().filter(DungeonBranch::crafted)));
    }

    private static List<SpawnTable> tables(Stream<DungeonBranch> branches) {
        return branches.map(branch -> SpawnTable.of(branch.name())).toList();
    }

    /**
     * The branch called {@code name}; null: the main one, as in an area made before areas said.
     *
     * @throws IllegalArgumentException if there is none
     */
    public SpawnTable branch(String name) {
        return name == null ? main : Stream.of(List.of(main), wings, everyGames, crafted).flatMap(List::stream)
                .filter(table -> table.dungeonBranch().name().equals(name)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("branch: there is no " + name));
    }

    /**
     * The wings entered from the main area at {@code depth}, in the game made from {@code seed}: always the same ones,
     * and no wing twice in a game; those of every game last. Of the others fewer than the entrances there when no more
     * fit. None without a seed.
     */
    public List<DungeonBranch> wingsFrom(int depth, GameSeed seed) {
        return seed == null ? List.of() : Stream.concat(plan(seed).getOrDefault(depth, List.of()).stream(),
                everyGames.stream().map(SpawnTable::dungeonBranch).filter(wing -> wing.enteredFrom(depth))).toList();
    }

    /**
     * The crafted floors entered from the main area at {@code depth}, in the game made from {@code seed}: always the
     * same, each at one of the depths the main branch says, and no two at one. None without a seed.
     */
    public List<DungeonBranch> craftedFrom(int depth, GameSeed seed) {
        List<Integer> depths = new ArrayList<>(main.dungeonBranch().craftedDepths());
        if (seed == null || !depths.contains(depth)) {
            return List.of();
        }
        // Its own draws, so that a new crafted floor moves no wing and no promise, which is the first split.
        SplittableRandom rng = new SplittableRandom(seed.value());
        rng.split();
        Collections.shuffle(depths, rng.split());
        int place = depths.indexOf(depth);
        return place < crafted.size() ? List.of(crafted.get(place).dungeonBranch()) : List.of();
    }

    /**
     * What the main area at {@code depth} is promised to have, in the game made from {@code seed}: always the same, and
     * each {@link Promise} at one of its depths. Without a seed only those that every game has on the same floor.
     */
    public List<Promise> promises(int depth, GameSeed seed) {
        List<Promise> all = main.dungeonBranch().promises();
        Draws draws = seed == null ? null : new Draws(new SplittableRandom(seed.value()).split());
        List<Promise> here = new ArrayList<>();
        for (Promise promise : all) {
            List<Integer> depths = promise.depths();
            if (promise.settled() ? depths.getFirst() == depth
                    : draws != null && depths.get((int) draws.uniform(0.0, depths.size()).value()) == depth) {
                here.add(promise);
            }
        }
        return here;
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
