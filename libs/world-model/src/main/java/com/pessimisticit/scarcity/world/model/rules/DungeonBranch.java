package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Quality;
import com.pessimisticit.scarcity.world.model.Scenery;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * A branch of the dungeon: which mobs live in it and which items lie in it, how common each is, and how many there
 * are (docs/areas.md, "What lives on a floor", "What lies on a floor"; #1507, #1627). {@code libs/codex} has the
 * game's, one class each; {@link SpawnTable} draws from one. An item's home floor is counted from 1 at the top: an
 * area's {@code depth} + 1.
 */
public interface DungeonBranch {

    /** Its name, which {@link SpawnTable#of} finds it by. */
    String name();

    /** What its area at {@code depth} is called, before it is made too: {@code Dungeon 3}. */
    default String areaName(int depth) {
        return name().substring(0, 1).toUpperCase(Locale.ROOT) + name().substring(1) + " " + depth;
    }

    /** The fewest stairs down an area of it has, given the room. */
    default int minStairsDown() {
        return 1;
    }

    /** The most stairs down an area of it has; each number from {@link #minStairsDown} is as likely. */
    default int maxStairsDown() {
        return 1;
    }

    /**
     * Whether the area at {@code depth} is its bottom: it has no stairs down, and the {@link #prize} and the
     * {@link #hoard} instead.
     */
    default boolean isBottom(int depth) {
        return false;
    }

    /** How many wings each of its depths has an entrance to; none for the others (docs/areas.md, "Wings"). */
    default Map<Integer, Integer> wingEntrances() {
        return Map.of();
    }

    /** Whether it can be a wing entered from the main dungeon at {@code depth}. */
    default boolean enteredFrom(int depth) {
        return false;
    }

    /**
     * Whether every game has it, if it is a wing: its entrance is then one more than those of
     * {@link #wingEntrances}.
     */
    default boolean inEveryGame() {
        return false;
    }

    /** The prototype of the item at its bottom, where stairs down would have been; null for none. */
    default String prize() {
        return null;
    }

    /** How many items lie in a heap at its bottom, where stairs down would have been: the reward of a wing. */
    default int hoard() {
        return 0;
    }

    /**
     * What it is made from if it is a crafted floor, a single area drawn by hand that every game has (docs/areas.md,
     * "Crafted floors"); null for a branch whose areas are generated.
     */
    default FloorPlan plan() {
        return null;
    }

    /** Whether it is a crafted floor and no wing. */
    default boolean crafted() {
        return plan() != null;
    }

    /** The depths of which each has an entrance to a crafted floor, as far as there are any. */
    default List<Integer> craftedDepths() {
        return List.of();
    }

    /**
     * How likely each way to make its areas is, by name ({@code GeneratedAreas}, libs/world-seed); those not named are
     * never used. Empty: every way, as likely as they are by themselves.
     */
    default Map<String, Double> ways() {
        return Map.of();
    }

    /** The materials its walls may be of ({@code Materials}), each as likely as its own weight says; empty: any. */
    default List<String> walls() {
        return List.of();
    }

    /** What its floors may be made of: one listed twice is twice as likely. */
    default List<Floor> floors() {
        return List.of(Floor.values());
    }

    /** The depths whose areas are far bigger than the others. */
    default Set<Integer> extraLargeDepths() {
        return Set.of();
    }

    /** The floor space per mob, on average. */
    double squareMetresPerMob();

    /**
     * The least open floor a generated area of it has, in square metres; 0 for no least. The generator redraws an
     * area with less.
     */
    default double minFloorArea() {
        return 0.0;
    }

    /** The mobs that live in it, by prototype name, each under one rarity. */
    Map<Rarity, List<String>> mobs();

    /**
     * The level its area at {@code depth} is meant for: a mob of that level is the likeliest there, and a character is
     * expected to be about as high on reaching it.
     */
    double mobLevel(int depth);

    /**
     * How rare a mob stronger than its floor is meant for is: the sd of the curve there, in the logarithm of the mob's
     * level over the floor's. Less than for a weaker one, as it is the one that kills.
     */
    default double strongerSpread() {
        return 0.2;
    }

    /** How rare a mob weaker than its floor is meant for is, likewise. */
    default double weakerSpread() {
        return 0.3;
    }

    /** The floor space per find, on average: a stash of one item, or of a few of a {@code count} item. */
    double squareMetresPerFind();

    /** The items that lie in it, each under one rarity; none, and its floors are bare. */
    Map<Rarity, List<Find>> finds();

    /** The floor space per piece of scenery, on average. */
    default double squareMetresPerScenery() {
        return 60.0;
    }

    /**
     * What it is furnished with, by prototype name ({@code Scenery}), each under one rarity, alike on every floor: this
     * is what gives a branch its look. None, and its floors are bare.
     */
    default Map<Rarity, List<String>> scenery() {
        return Map.of();
    }

    /**
     * What stands round the altar of one of its floors (docs/areas.md, "Altars"), by prototype name ({@code Scenery}),
     * each under one rarity: none of them on a wall, and both solid ones and ones walked over among them. None, and
     * its floors have no altar.
     */
    default Map<Rarity, List<String>> altarFixtures() {
        return Map.of();
    }

    /**
     * What the fortress of one of its floors is furnished with (docs/areas.md, "Fortresses"), by prototype name
     * ({@code Scenery}), for each {@link Fitting} each under one rarity: the hangings all on a wall, the rest solid and
     * on the floor. None, and its floors have no fortress.
     */
    default Map<Fitting, Map<Rarity, List<String>>> fortressFittings() {
        return Map.of();
    }

    /** The floor space per mark of wear, on average. */
    default double squareMetresPerMark() {
        return 30.0;
    }

    /**
     * The wear of its floors and walls, by prototype name ({@code Scenery}), each under one rarity. Marks lie closer
     * together than the {@link #scenery} and none is in the way.
     */
    default Map<Rarity, List<String>> marks() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.FLOOR_STAIN, Scenery.SCUFFS, Scenery.FLOOR_CRACK, Scenery.PEBBLES,
                        Scenery.WALL_CRACK),
                Rarity.UNCOMMON, List.of(Scenery.MOULD, Scenery.SCORCH, Scenery.PUDDLE, Scenery.WEEDS, Scenery.DAMP),
                Rarity.RARE, List.of(Scenery.FERN, Scenery.IVY, Scenery.GARGOYLE, Scenery.WALL_ALTAR));
    }

    /** How rarely an item strays above its home floor: the curve's sd there, in the logarithm of floor over home. */
    default double findSpreadAboveHome() {
        return 0.6;
    }

    /** How long an item lingers below its home floor: far longer than a mob, as plain things are left everywhere. */
    default double findSpreadBelowHome() {
        return 1.2;
    }

    /** The weight, on every floor, of a find or a piece of a mob's kit being of no special quality. */
    default double plainWeight() {
        return 10.0;
    }

    /** How rarely a special quality strays above its home floor, as {@link #findSpreadAboveHome} says for an item. */
    default double qualitySpreadAboveHome() {
        return 0.35;
    }

    /** How long a special quality lingers below its home floor. */
    default double qualitySpreadBelowHome() {
        return 0.4;
    }

    /** The special qualities a find or a piece of a mob's kit may have instead. */
    default List<QualityWeight> qualities() {
        return List.of(new QualityWeight(Quality.CRUDE, 5.0, 1.0),
                new QualityWeight(Quality.FINE, 3.0, 12.0),
                new QualityWeight(Quality.MASTERWORK, 1.0, 25.0));
    }

    /** How likely a mob at {@code depth} has an enchantment of its own; none where a new character starts. */
    default double enchantedMobs(int depth) {
        return Math.min(0.25, 0.015 * depth);
    }

    /**
     * How likely a find at {@code depth} that can be worn or wielded is enchanted. Jewellery, which is worth nothing by
     * itself, always is.
     */
    default double enchantedShare(int depth) {
        return Math.min(0.4, 0.03 + 0.02 * depth);
    }

    /** What every game has on some of its floors, beside what is drawn for them. */
    default List<Promise> promises() {
        return List.of();
    }

    /** How likely an item is of {@code quality}: {@code weight} on {@code homeFloor}, less away from it. */
    record QualityWeight(Quality quality, double weight, double homeFloor) {
        public QualityWeight {
            Check.of("quality").required(quality);
            Check.of("weight").positive(weight);
            Check.of("homeFloor").positive(homeFloor);
        }
    }
}
