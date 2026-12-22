package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Content;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.Quality;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import com.pessimisticit.scarcity.world.model.mob.Mobs;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * What lives on each floor of a branch of the dungeon (docs/resources.md, "What lives on a level"; #1507), from the
 * content's {@code /spawns.json}. A species' chance on a floor is its weight there over the sum of all: how common it
 * is in the branch ({@link Commonness}) times how well the floor suits it, {@code exp(-(ln(floor / home) / sd)^2 / 2)}:
 * 1 on its home floor, falling with the ratio of the two on either side and never 0. A floor is an area's
 * {@code depth} + 1.
 *
 * @param squareMetresPerMob the area of a level's box per mob, on average
 * @param floorsPerLevel how many floors deeper a species lives for each level it is above 1: its home floor is
 *     {@code 1 + floorsPerLevel * (level - 1)}, and at least 1
 * @param shallower the sd above the home floor, in the logarithm of the ratio: how rarely it strays up
 * @param deeper the sd below the home floor: how long it lingers
 * @param commonness the species of the branch, by how common they are
 * @param homeFloors home floors that differ from the rule's, by species
 * @param plainWeight the weight of a kit's piece being of no special quality, on every floor
 * @param qualities the special qualities a kit's piece may have instead
 */
public record SpawnTable(
        @JsonProperty(required = true) double squareMetresPerMob,
        @JsonProperty(required = true) double floorsPerLevel,
        @JsonProperty(required = true) double shallower,
        @JsonProperty(required = true) double deeper,
        @JsonProperty(required = true) List<Commonness> commonness,
        @JsonProperty(required = true) Map<String, Double> homeFloors,
        @JsonProperty(required = true) double plainWeight,
        @JsonProperty(required = true) List<QualityWeight> qualities) {

    /** The main dungeon, the only branch so far. */
    public static final String DUNGEON = "dungeon";

    /** The species of one commonness, each of {@code weight}. */
    public record Commonness(
            @JsonProperty(required = true) String name,
            @JsonProperty(required = true) double weight,
            @JsonProperty(required = true) List<String> species) {
        public Commonness {
            Check.text(name, "name");
            Check.positive(weight, "weight");
            species = List.copyOf(species);
        }
    }

    /** How likely a piece of a kit is of {@code quality}: {@code weight} on {@code homeFloor}, less away from it. */
    public record QualityWeight(
            @JsonProperty(required = true) Quality quality,
            @JsonProperty(required = true) double weight,
            @JsonProperty(required = true) double homeFloor) {
        public QualityWeight {
            Check.required(quality, "quality");
            Check.positive(weight, "weight");
            Check.positive(homeFloor, "homeFloor");
        }
    }

    /** The file's shape. */
    record File(@JsonProperty(required = true) Map<String, SpawnTable> branches) {
    }

    /**
     * @throws IllegalArgumentException if it names no species, one there isn't, or one twice, or a home floor for a
     *     species it doesn't have
     */
    public SpawnTable {
        Check.positive(squareMetresPerMob, "squareMetresPerMob");
        Check.positive(floorsPerLevel, "floorsPerLevel");
        Check.positive(shallower, "shallower");
        Check.positive(deeper, "deeper");
        Check.positive(plainWeight, "plainWeight");
        commonness = List.copyOf(commonness);
        qualities = List.copyOf(qualities);
        homeFloors = Collections.unmodifiableMap(new LinkedHashMap<>(homeFloors));
        List<String> species = names(commonness);
        homeFloors.forEach((name, floor) -> {
            Check.positive(floor, "homeFloors." + name);
            if (!species.contains(name)) {
                throw new IllegalArgumentException("homeFloors: " + name + " is not in the branch");
            }
        });
    }

    private static List<String> names(List<Commonness> commonness) {
        List<String> names = new ArrayList<>();
        for (Commonness each : commonness) {
            for (String name : each.species()) {
                if (Mobs.prototype(name).isEmpty()) {
                    throw new IllegalArgumentException("species: there is no " + name);
                }
                if (names.contains(name)) {
                    throw new IllegalArgumentException("species: " + name + " is listed twice");
                }
                names.add(name);
            }
        }
        if (names.isEmpty()) {
            throw new IllegalArgumentException("species: at least one is needed");
        }
        return names;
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

    /** The floor {@code species} is likeliest on. */
    public double homeFloor(String species) {
        Double given = homeFloors.get(species);
        if (given != null) {
            return given;
        }
        Species prototype = Mobs.prototype(species).orElseThrow();
        return Math.max(1.0, 1.0 + floorsPerLevel * (prototype.attributes().level() - 1.0));
    }

    /** The weight on the level at {@code depth} of each species of radius {@code maxRadius} or less, in the table's order. */
    public Map<String, Double> weights(int depth, double maxRadius) {
        Map<String, Double> weights = new LinkedHashMap<>();
        for (Commonness each : commonness) {
            for (String species : each.species()) {
                if (Mobs.prototype(species).orElseThrow().radius() <= maxRadius) {
                    weights.put(species, each.weight() * suits(depth, homeFloor(species)));
                }
            }
        }
        return weights;
    }

    /** The chance of each species on the level at {@code depth}, in the table's order. */
    public Map<String, Double> chances(int depth) {
        Map<String, Double> chances = weights(depth, Double.POSITIVE_INFINITY);
        double total = chances.values().stream().mapToDouble(Double::doubleValue).sum();
        chances.replaceAll((_, weight) -> weight / total);
        return chances;
    }

    /**
     * One species of radius {@code maxRadius} or less, drawn by weight for the level at {@code depth}, unlogged. The
     * table must have one that small.
     */
    public String draw(RandomGenerator rng, int depth, double maxRadius) {
        Map<String, Double> weights = weights(depth, maxRadius);
        int index = Draws.categorical(rng, List.copyOf(weights.values())).value();
        return List.copyOf(weights.keySet()).get(index);
    }

    /**
     * The kit of {@code species} on the level at {@code depth}: each piece that names no quality given one, or left
     * plain, by a draw of its own, unlogged. A piece that names one keeps it, and jewellery takes none.
     */
    public List<Kit> kit(RandomGenerator rng, String species, int depth) {
        List<Double> weights = new ArrayList<>();
        weights.add(plainWeight);
        qualities.forEach(each -> weights.add(each.weight() * suits(depth, each.homeFloor())));
        return Kit.of(species).stream().map(kit -> withQuality(rng, kit, weights)).toList();
    }

    private Kit withQuality(RandomGenerator rng, Kit kit, List<Double> weights) {
        ItemTemplate item = kit.item();
        boolean takesOne = ItemPrototypes.get(item.prototype()) instanceof Equippable equippable && equippable.takesQuality();
        if (item.quality() != null || !takesOne) {
            return kit;
        }
        int index = Draws.categorical(rng, weights).value();
        return index == 0 ? kit : new Kit(new ItemTemplate(item.prototype(), qualities.get(index - 1).quality()), kit.p());
    }

    /** How well the level at {@code depth} suits what lives on floor {@code home}: 1 there, less either side. */
    private double suits(int depth, double home) {
        double off = Math.log((depth + 1) / home);
        double spread = off < 0 ? shallower : deeper;
        return Math.exp(-(off / spread) * (off / spread) / 2.0);
    }

    /** The content's branches, read on first use. */
    private static final class Standard {
        private static final Map<String, SpawnTable> BRANCHES = Content.get().read("/spawns.json", File.class).branches();

        private Standard() {
        }
    }
}
