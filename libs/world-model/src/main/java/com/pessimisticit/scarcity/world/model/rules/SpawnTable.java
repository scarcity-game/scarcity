package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Content;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import com.pessimisticit.scarcity.world.model.mob.Mobs;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;

/**
 * What lives on each floor of a {@link DungeonBranch} (docs/resources.md, "What lives on a floor"; #1507). A species'
 * chance on a floor is its weight there over the sum of all: its {@link Rarity}'s in the branch times how well the floor
 * suits it, {@code exp(-(ln(floor / home) / sd)^2 / 2)}: 1 on its home floor, falling with the ratio of the two on either
 * side and never 0. A floor is an area's {@code depth} + 1.
 */
public record SpawnTable(DungeonBranch dungeonBranch) {

    /** The name of the main dungeon, the only branch so far. */
    public static final String DUNGEON = "dungeon";

    /** @throws IllegalArgumentException if the branch names no species, one there isn't, or one twice */
    public SpawnTable {
        Check.positive(dungeonBranch.squareMetresPerMob(), "squareMetresPerMob");
        Set<String> names = new HashSet<>();
        for (List<String> mobs : dungeonBranch.mobs().values()) {
            for (String name : mobs) {
                if (Mobs.prototype(name).isEmpty()) {
                    throw new IllegalArgumentException("mobs: there is no " + name);
                }
                if (!names.add(name)) {
                    throw new IllegalArgumentException("mobs: " + name + " is listed twice");
                }
            }
        }
        if (names.isEmpty()) {
            throw new IllegalArgumentException("mobs: at least one is needed");
        }
    }

    /**
     * The table of {@code branch}.
     *
     * @throws IllegalArgumentException if there is no such branch
     */
    public static SpawnTable of(String branch) {
        SpawnTable table = Standard.BRANCHES.get(branch);
        if (table == null) {
            throw new IllegalArgumentException("branch: unknown '" + branch + "', not one of " + Standard.BRANCHES.keySet());
        }
        return table;
    }

    /** The weight on the floor at {@code depth} of each species of radius {@code maxRadius} or less, in the draw's order. */
    public Map<String, Double> weights(int depth, double maxRadius) {
        Map<String, Double> weights = new LinkedHashMap<>();
        for (Rarity rarity : Rarity.values()) {
            for (String name : dungeonBranch.mobs().getOrDefault(rarity, List.of())) {
                Species species = Mobs.prototype(name).orElseThrow();
                if (species.radius() <= maxRadius) {
                    weights.put(name, rarity.weight() * suits(depth, dungeonBranch.homeFloor(species)));
                }
            }
        }
        return weights;
    }

    /** The chance of each species on the floor at {@code depth}, in the draw's order. */
    public Map<String, Double> chances(int depth) {
        Map<String, Double> chances = weights(depth, Double.POSITIVE_INFINITY);
        double total = chances.values().stream().mapToDouble(Double::doubleValue).sum();
        chances.replaceAll((_, weight) -> weight / total);
        return chances;
    }

    /**
     * One species of radius {@code maxRadius} or less, drawn by weight for the floor at {@code depth}, unlogged. The
     * table must have one that small.
     */
    public String draw(RandomGenerator rng, int depth, double maxRadius) {
        Map<String, Double> weights = weights(depth, maxRadius);
        int index = Draws.categorical(rng, List.copyOf(weights.values())).value();
        return List.copyOf(weights.keySet()).get(index);
    }

    /**
     * The kit of {@code species} on the floor at {@code depth}: each piece that names no quality given one, or left
     * plain, by a draw of its own, unlogged. A piece that names one keeps it, and jewellery takes none.
     */
    public List<Kit> kit(RandomGenerator rng, String species, int depth) {
        List<Double> weights = new ArrayList<>();
        weights.add(dungeonBranch.plainWeight());
        dungeonBranch.qualities().forEach(each -> weights.add(each.weight() * suits(depth, each.homeFloor())));
        return Kit.of(species).stream().map(kit -> withQuality(rng, kit, weights)).toList();
    }

    private Kit withQuality(RandomGenerator rng, Kit kit, List<Double> weights) {
        ItemTemplate item = kit.item();
        boolean takesOne = ItemPrototypes.get(item.prototype()) instanceof Equippable equippable && equippable.takesQuality();
        if (item.quality() != null || !takesOne) {
            return kit;
        }
        int index = Draws.categorical(rng, weights).value();
        return index == 0 ? kit : new Kit(new ItemTemplate(item.prototype(), dungeonBranch.qualities().get(index - 1).quality()), kit.p());
    }

    /** How well the floor at {@code depth} suits what lives on floor {@code home}: 1 there, less either side. */
    private double suits(int depth, double home) {
        double off = Math.log((depth + 1) / home);
        double spread = off < 0 ? dungeonBranch.spreadAboveHome() : dungeonBranch.spreadBelowHome();
        return Math.exp(-(off / spread) * (off / spread) / 2.0);
    }

    /** The content's branches, read on first use. */
    private static final class Standard {
        private static final Map<String, SpawnTable> BRANCHES = Content.get().branches().stream()
                .collect(Collectors.toUnmodifiableMap(DungeonBranch::name, SpawnTable::new));

        private Standard() {
        }
    }
}
