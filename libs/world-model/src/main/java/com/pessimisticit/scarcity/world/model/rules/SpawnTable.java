package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Content;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Quality;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import com.pessimisticit.scarcity.world.model.item.Jewellery;
import com.pessimisticit.scarcity.world.model.mob.Mobs;
import com.pessimisticit.scarcity.world.model.mob.Species;
import com.pessimisticit.scarcity.world.model.mob.Variant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;

/**
 * What lives and what lies on each floor of a {@link DungeonBranch} (docs/areas.md, "What lives on a floor", "What
 * lies on a floor"; #1507, #1627). The chance of a species, or of a {@link Find}, on a floor is its weight there over
 * the sum of all: its {@link Rarity}'s in the branch times how well the floor suits it,
 * {@code exp(-(ln(floor / home) / sd)^2 / 2)}: 1 on its home floor, falling with the ratio of the two on either side
 * and never 0. A floor is an area's {@code depth} + 1.
 */
public record SpawnTable(DungeonBranch dungeonBranch) {

    /** The name of the main dungeon. */
    public static final String DUNGEON = "dungeon";

    /** How likely an item of a hoard that can be enchanted is. */
    private static final double HOARD_ENCHANTED = 0.5;

    private static final Set<Rarity> EVERY = EnumSet.allOf(Rarity.class);

    /** @throws IllegalArgumentException if the branch names no species, or a species or an item there isn't or twice */
    public SpawnTable {
        Check.of("squareMetresPerMob").positive(dungeonBranch.squareMetresPerMob());
        Check.of("minFloorArea").nonNegative(dungeonBranch.minFloorArea());
        Set<String> names = new HashSet<>();
        for (List<String> mobs : dungeonBranch.mobs().values()) {
            for (String name : mobs) {
                if (Mobs.standard().prototype(name).isEmpty()) {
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
        checkFinds(dungeonBranch);
        Check.of("squareMetresPerScenery").positive(dungeonBranch.squareMetresPerScenery());
        if (dungeonBranch.prize() != null) {
            ItemPrototypes.standard().get(dungeonBranch.prize());
        }
        if (dungeonBranch.plan() != null) {
            dungeonBranch.plan().checkNames();
        }
        dungeonBranch.walls().forEach(Materials.standard()::get);
        dungeonBranch.scenery().values().forEach(pieces -> pieces.forEach(Scenery::of));
        Check.of("squareMetresPerMark").positive(dungeonBranch.squareMetresPerMark());
        dungeonBranch.marks().values().forEach(marks -> marks.forEach(SpawnTable::checkMark));
        checkFixtures(dungeonBranch);
        checkFittings(dungeonBranch);
    }

    private static void checkFittings(DungeonBranch dungeonBranch) {
        Map<Fitting, Map<Rarity, List<String>>> fittings = dungeonBranch.fortressFittings();
        if (!fittings.isEmpty() && fittings.size() < Fitting.values().length) {
            throw new IllegalArgumentException("fortressFittings: every fitting needs some");
        }
        fittings.forEach((fitting, pieces) -> pieces.values().stream().flatMap(List::stream).map(Scenery::of)
                .forEach(piece -> {
                    if (piece.mounted() != (fitting == Fitting.HANGING) || piece.overlap() != piece.mounted()) {
                        throw new IllegalArgumentException("fortressFittings: " + piece.prototype()
                                + " can't be " + fitting);
                    }
                }));
    }

    private static void checkFixtures(DungeonBranch dungeonBranch) {
        List<Scenery> fixtures = dungeonBranch.altarFixtures().values().stream().flatMap(List::stream)
                .map(Scenery::of).toList();
        if (fixtures.stream().anyMatch(Scenery::mounted)) {
            throw new IllegalArgumentException("altarFixtures: none may be on a wall, an altar has none near");
        }
        if (!fixtures.isEmpty() && (fixtures.stream().allMatch(Scenery::overlap)
                || fixtures.stream().noneMatch(Scenery::overlap))) {
            throw new IllegalArgumentException("altarFixtures: need both solid ones and ones walked over");
        }
    }

    private static void checkMark(String name) {
        if (!Scenery.of(name).overlap()) {
            throw new IllegalArgumentException("marks: " + name + " is in the way");
        }
    }

    private static void checkFinds(DungeonBranch dungeonBranch) {
        Check.of("squareMetresPerFind").positive(dungeonBranch.squareMetresPerFind());
        Set<String> names = new HashSet<>();
        for (List<Find> finds : dungeonBranch.finds().values()) {
            for (Find find : finds) {
                Item item = ItemPrototypes.standard().get(find.prototype());
                if (find.most() > 1 && item.measure() != Item.Measure.COUNT) {
                    throw new IllegalArgumentException("finds: a " + find.prototype() + " is found one at a time");
                }
                if (!names.add(find.prototype())) {
                    throw new IllegalArgumentException("finds: " + find.prototype() + " is listed twice");
                }
            }
        }
        for (Promise promise : dungeonBranch.promises()) {
            if (!names.containsAll(promise.oneOf())) {
                throw new IllegalArgumentException("promises: not all are found there: " + promise.oneOf());
            }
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
            throw new IllegalArgumentException(
                    "branch: unknown '" + branch + "', not one of " + Standard.BRANCHES.keySet());
        }
        return table;
    }

    /**
     * The weight on the floor at {@code depth} of each species of radius {@code maxRadius} or less, in the draw's
     * order.
     */
    public Map<String, Double> weights(int depth, double maxRadius) {
        Map<String, Double> weights = new LinkedHashMap<>();
        double floorLevel = dungeonBranch.mobLevel(depth);
        for (Rarity rarity : Rarity.values()) {
            for (String name : dungeonBranch.mobs().getOrDefault(rarity, List.of())) {
                Species species = Mobs.standard().prototype(name).orElseThrow();
                if (species.radius() <= maxRadius) {
                    weights.put(name, rarity.weight() * suits(floorLevel / species.attributes().level(),
                            dungeonBranch.strongerSpread(), dungeonBranch.weakerSpread()));
                }
            }
        }
        return weights;
    }

    /** The chance of each species on the floor at {@code depth}, in the draw's order. */
    public Map<String, Double> chances(int depth) {
        return shares(weights(depth, Double.POSITIVE_INFINITY));
    }

    /** The weight on the floor at {@code depth} of each find of {@code rarities}, in the draw's order. */
    private Map<Find, Double> findWeights(int depth, Set<Rarity> rarities) {
        Map<Find, Double> weights = new LinkedHashMap<>();
        for (Rarity rarity : rarities) {
            for (Find find : dungeonBranch.finds().getOrDefault(rarity, List.of())) {
                weights.put(find, rarity.weight() * suits((depth + 1) / find.homeFloor(),
                        dungeonBranch.findSpreadAboveHome(), dungeonBranch.findSpreadBelowHome()));
            }
        }
        return weights;
    }

    /** The chance of each find on the floor at {@code depth}, in the draw's order. */
    public Map<Find, Double> findChances(int depth) {
        return shares(findWeights(depth, EVERY));
    }

    /** {@code weights}, each over the sum of all. */
    private static <T> Map<T, Double> shares(Map<T, Double> weights) {
        double total = weights.values().stream().mapToDouble(Double::doubleValue).sum();
        weights.replaceAll((_, weight) -> weight / total);
        return weights;
    }

    /** One of the keys of {@code weights}, drawn by weight. */
    private static <T> T pick(RandomGenerator rng, Map<T, Double> weights) {
        int index = new Draws(rng).categorical(List.copyOf(weights.values())).value();
        return List.copyOf(weights.keySet()).get(index);
    }

    /**
     * One mob of radius {@code maxRadius} or less for the floor at {@code depth}, unlogged: its species by weight,
     * then its level, its build and its own enchantment ({@link Variant#draw}). The table must have a species that
     * small.
     */
    public Variant draw(RandomGenerator rng, int depth, double maxRadius) {
        return variant(rng, pick(rng, weights(depth, maxRadius)), depth, maxRadius);
    }

    /**
     * {@code size} mobs of one faction for the floor at {@code depth}, as an altar's guards are, unlogged: the faction
     * first, by the summed {@link #weights} of its species among those that attack players, then each of them as
     * {@link #draw} does, among that faction's. The table must have such a species of radius {@code maxRadius} or less.
     */
    public List<Variant> band(RandomGenerator rng, int size, int depth, double maxRadius) {
        Map<String, Double> species = weights(depth, maxRadius);
        Map<String, Double> factions = new LinkedHashMap<>();
        species.forEach((name, weight) -> {
            if (Factions.standard().attacksPlayers(factionOf(name))) {
                factions.merge(factionOf(name), weight, Double::sum);
            }
        });
        String faction = pick(rng, factions);
        species.keySet().removeIf(name -> !faction.equals(factionOf(name)));
        List<Variant> band = new ArrayList<>(size);
        for (int each = 0; each < size; each++) {
            band.add(variant(rng, pick(rng, species), depth, maxRadius));
        }
        return band;
    }

    private static String factionOf(String species) {
        return Mobs.standard().prototype(species).orElseThrow().faction();
    }

    private Variant variant(RandomGenerator rng, String species, int depth, double maxRadius) {
        return Variant.draw(rng, Mobs.standard().prototype(species).orElseThrow(), dungeonBranch.mobLevel(depth),
                maxRadius, dungeonBranch.enchantedMobs(depth));
    }

    /**
     * One find for the floor at {@code depth}, unlogged and without an id: which, by weight; its quality, if it takes
     * one, by the rule of {@link #kit}; how many, if it may be several; then each of them made
     * ({@link ItemTemplate#make}), and enchanted or not ({@link Enchanting}). The branch must have finds.
     */
    public Item find(RandomGenerator rng, int depth) {
        Find find = pick(rng, findWeights(depth, EVERY));
        ItemTemplate template = withQuality(rng, new ItemTemplate(find.prototype()), qualityWeights(depth));
        int count = find.most() == 1 ? 1 : (int) new Draws(rng).uniform(1.0, find.most() + 1.0).value();
        return enchanting(depth).perhaps(rng, template.make(rng, count), dungeonBranch.enchantedShare(depth));
    }

    /**
     * The find for the floor at {@code depth} that keeps {@code promise}, unlogged and without an id: like any other of
     * its kind there ({@link #find}), but as many as one find ever is, and enchanted only if promised so.
     */
    public Item promised(RandomGenerator rng, int depth, Promise promise) {
        Map<Find, Double> weights = findWeights(depth, EVERY);
        weights.keySet().removeIf(find -> !promise.oneOf().contains(find.prototype()));
        Find find = pick(rng, weights);
        ItemTemplate template = withQuality(rng, new ItemTemplate(find.prototype()), qualityWeights(depth));
        Item item = template.make(rng, find.most());
        return promise.enchanted() ? enchanting(depth).perhaps(rng, item, 1.0) : item;
    }

    /**
     * {@code item}, of the gear of a mob made at {@code depth}: jewellery enchanted as on the floor
     * ({@link Enchanting}), unlogged; anything else itself, with no draw. There is no plain jewellery.
     */
    public Item jewelled(RandomGenerator rng, Item item, int depth) {
        return item instanceof Jewellery ? enchanting(depth).perhaps(rng, item, 1.0) : item;
    }

    private static Enchanting enchanting(int depth) {
        return new Enchanting(Content.get().enchantments(), depth);
    }

    /**
     * The hoard at the branch's bottom, at {@code depth}, without ids: as many finds as it says
     * ({@link DungeonBranch#hoard}), no two alike, none of the common ones, each that takes a quality of a
     * good one, and each that can be enchanted as likely as not.
     */
    public List<Item> hoard(RandomGenerator rng, int depth) {
        Map<Find, Double> left = findWeights(depth, EnumSet.complementOf(EnumSet.of(Rarity.COMMON)));
        List<Item> hoard = new ArrayList<>();
        while (hoard.size() < dungeonBranch.hoard() && !left.isEmpty()) {
            Find find = pick(rng, left);
            left.remove(find);
            ItemTemplate item = new ItemTemplate(find.prototype());
            Item made = (takesQuality(item) ? new ItemTemplate(find.prototype(), pick(rng, goodQualities(depth)))
                    : item).make(rng);
            hoard.add(enchanting(depth).perhaps(rng, made, HOARD_ENCHANTED));
        }
        return hoard;
    }

    /** {@code treasure}, made at {@code depth}, without an id. */
    public Item treasure(RandomGenerator rng, int depth, Treasure treasure) {
        String prototype = treasure.oneOf().get((int) new Draws(rng).uniform(0.0, treasure.oneOf().size()).value());
        ItemTemplate plain = new ItemTemplate(prototype);
        Item item = (takesQuality(plain) ? new ItemTemplate(prototype,
                treasure.quality() == null ? pick(rng, goodQualities(depth)) : treasure.quality()) : plain).make(rng);
        List<EnchantmentKind> kinds = Content.get().enchantments().stream()
                .filter(kind -> !treasure.never().contains(kind.enchantmentOf().at(1).name())).toList();
        return treasure.enchanted() ? new Enchanting(kinds, depth).perhaps(rng, item, 1.0) : item;
    }

    /** The weight at {@code depth} of each of the branch's qualities that is better than plain. */
    private Map<Quality, Double> goodQualities(int depth) {
        Map<Quality, Double> weights = new LinkedHashMap<>();
        dungeonBranch.qualities().stream().filter(each -> each.quality() != Quality.CRUDE)
                .forEach(each -> weights.put(each.quality(), weight(each, depth)));
        return weights;
    }

    /** One piece of scenery, drawn by its rarity, unlogged and as its prototype is. The branch must have some. */
    public Scenery scenery(RandomGenerator rng) {
        return piece(rng, dungeonBranch.scenery());
    }

    /** One mark of wear, likewise. */
    public Scenery mark(RandomGenerator rng) {
        return piece(rng, dungeonBranch.marks());
    }

    /**
     * One of what stands round an altar, likewise: one walked over if {@code overlap}, else a solid one. The branch
     * must have some.
     */
    public Scenery altarFixture(RandomGenerator rng, boolean overlap) {
        Map<Rarity, List<String>> pieces = new EnumMap<>(Rarity.class);
        dungeonBranch.altarFixtures().forEach((rarity, names) -> pieces.put(rarity,
                names.stream().filter(name -> Scenery.of(name).overlap() == overlap).toList()));
        return piece(rng, pieces);
    }

    /** One of what furnishes a fortress for {@code fitting}, likewise. The branch must have some. */
    public Scenery fitting(RandomGenerator rng, Fitting fitting) {
        return piece(rng, dungeonBranch.fortressFittings().get(fitting));
    }

    private static Scenery piece(RandomGenerator rng, Map<Rarity, List<String>> pieces) {
        Map<String, Double> weights = new LinkedHashMap<>();
        for (Rarity rarity : Rarity.values()) {
            pieces.getOrDefault(rarity, List.of())
                    .forEach(name -> weights.put(name, rarity.weight()));
        }
        return Scenery.of(pick(rng, weights));
    }

    /**
     * The kit of {@code species} on the floor at {@code depth}: each piece that names no quality given one, or left
     * plain, by a draw of its own, unlogged. A piece that names one keeps it, and jewellery takes none
     * ({@link #jewelled}).
     */
    public List<Kit> kit(RandomGenerator rng, String species, int depth) {
        List<Double> weights = qualityWeights(depth);
        return Kit.of(species).stream().map(kit -> kit.of(withQuality(rng, kit.item(), weights))).toList();
    }

    /**
     * The weights of an item made for the floor at {@code depth} being plain, then of each of the branch's qualities.
     */
    private List<Double> qualityWeights(int depth) {
        List<Double> weights = new ArrayList<>();
        weights.add(dungeonBranch.plainWeight());
        dungeonBranch.qualities().forEach(each -> weights.add(weight(each, depth)));
        return weights;
    }

    private double weight(DungeonBranch.QualityWeight quality, int depth) {
        return quality.weight() * suits((depth + 1) / quality.homeFloor(), dungeonBranch.qualitySpreadAboveHome(),
                dungeonBranch.qualitySpreadBelowHome());
    }

    private static boolean takesQuality(ItemTemplate item) {
        return ItemPrototypes.standard()
                .get(item.prototype()) instanceof Equippable equippable && equippable.takesQuality();
    }

    /** {@code item} of a quality drawn by {@code weights}; itself, with no draw, if it names one or takes none. */
    private ItemTemplate withQuality(RandomGenerator rng, ItemTemplate item, List<Double> weights) {
        if (item.quality() != null || !takesQuality(item)) {
            return item;
        }
        int index = new Draws(rng).categorical(weights).value();
        return index == 0 ? item
                : new ItemTemplate(item.prototype(), dungeonBranch.qualities().get(index - 1).quality());
    }

    /**
     * How well a floor suits a thing, from the {@code ratio} of the floor, or the level it is meant for, to the
     * thing's: 1 when they are equal, less either side, by the sd {@code above} for a thing that belongs deeper and
     * {@code below} for one that belongs higher up.
     */
    private static double suits(double ratio, double above, double below) {
        double off = Math.log(ratio);
        double spread = off < 0 ? above : below;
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
