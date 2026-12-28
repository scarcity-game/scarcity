package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Quality;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * A branch of the dungeon: which mobs live in it and which items lie in it, how common each is, and how many there
 * are (docs/areas.md, "What lives on a floor", "What lies on a floor"; #1507, #1627). {@code libs/codex} has the
 * game's, one class each; {@link SpawnTable} draws from one. A home floor is counted from 1 at the top: an area's
 * {@code depth} + 1.
 */
public interface DungeonBranch {

    /** How many floors deeper a mob's home is for each level it is above 1. */
    double HOME_FLOORS_PER_MOB_LEVEL = 3.0;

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
     * The floor {@code species} is likeliest on, at least 1: {@code 1 + 3 * (level - 1)}, so a goblin (level 2) on 4.
     */
    default double homeFloor(Species species) {
        return Math.max(1.0, 1.0 + HOME_FLOORS_PER_MOB_LEVEL * (species.attributes().level() - 1.0));
    }

    /** How rarely a mob strays above its home floor: the sd of the curve there, in the logarithm of floor over home. */
    default double spreadAboveHome() {
        return 0.35;
    }

    /** How long a mob lingers below its home floor: the sd of the curve there, in the logarithm of floor over home. */
    default double spreadBelowHome() {
        return 0.4;
    }

    /** The floor space per find, on average: a stash of one item, or of a few of a {@code count} item. */
    double squareMetresPerFind();

    /** The items that lie in it, each under one rarity; none, and its floors are bare. */
    Map<Rarity, List<Find>> finds();

    /** How rarely an item strays above its home floor, oftener than a mob ({@link #spreadAboveHome}). */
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

    /** The special qualities a find or a piece of a mob's kit may have instead. */
    default List<QualityWeight> qualities() {
        return List.of(new QualityWeight(Quality.CRUDE, 5.0, 1.0),
                new QualityWeight(Quality.FINE, 3.0, 12.0),
                new QualityWeight(Quality.MASTERWORK, 1.0, 25.0));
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
