package com.pessimisticit.scarcity.codex.wing;

import com.pessimisticit.scarcity.codex.item.MainDungeonFinds;
import com.pessimisticit.scarcity.codex.mob.MainDungeon;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.rules.DungeonBranch;
import com.pessimisticit.scarcity.world.model.rules.Find;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A themed wing beside the main dungeon (docs/areas.md, "Wings"; #1642). How deep it goes and how strong its mobs are
 * follow from the floor it is entered from; a subclass is a theme: who lives there, what lies there and how it looks.
 */
abstract class Wing implements DungeonBranch {

    /**
     * The levels its areas are meant for, first to last, by the depth of the main dungeon it is entered from: about
     * what a character is expected to be then, and to become there.
     */
    private static final NavigableMap<Integer, List<Double>> MOB_LEVELS = new TreeMap<>(Map.of(
            4, List.of(9.0),
            8, List.of(16.0, 18.5, 21.0, 24.0),
            12, List.of(29.0, 31.0, 33.0, 35.0, 37.5, 40.0, 42.0, 44.0)));

    private final String name;
    private final Set<Integer> entrances;
    private final NavigableMap<Integer, List<Double>> mobLevels;

    /**
     * A wing called {@code name}, entered from one of the depths {@code entrances} of the main dungeon: those its own
     * creatures are of a level for.
     */
    Wing(String name, Set<Integer> entrances) {
        this.name = name;
        this.entrances = Set.copyOf(entrances);
        this.mobLevels = MOB_LEVELS;
    }

    /** One entered from {@code entrance} alone, whose areas are meant for {@code mobLevels}, first to last. */
    Wing(String name, int entrance, List<Double> mobLevels) {
        this.name = name;
        this.entrances = Set.of(entrance);
        this.mobLevels = new TreeMap<>(Map.of(entrance, mobLevels));
    }

    /** The species that belong here, by prototype name, by rarity. Every other one is a stray. */
    abstract Map<Rarity, List<String>> natives();

    /** The items that lie here, by prototype name, by rarity, at home where {@link MainDungeonFinds} says. */
    abstract Map<Rarity, List<String>> loot();

    @Override
    public final String name() {
        return name;
    }

    @Override
    public final boolean enteredFrom(int depth) {
        return entrances.contains(depth);
    }

    /** {@code Graveyard 3}, the third area of it; without the number when it has only one. */
    @Override
    public final String areaName(int depth) {
        String title = name.substring(0, 1).toUpperCase(Locale.ROOT) + name.substring(1);
        return levels(depth).size() == 1 ? title : title + " " + (depth - entrance(depth));
    }

    /** The depth it was entered from, if one of its areas is at {@code depth}: no two entrances' wings overlap. */
    private int entrance(int depth) {
        Integer entrance = mobLevels.lowerKey(depth);
        return entrance == null ? mobLevels.firstKey() : entrance;
    }

    private List<Double> levels(int depth) {
        return mobLevels.get(entrance(depth));
    }

    @Override
    public final boolean isBottom(int depth) {
        return depth - entrance(depth) >= levels(depth).size();
    }

    @Override
    public final double mobLevel(int depth) {
        List<Double> levels = levels(depth);
        return levels.get(Math.clamp(depth - entrance(depth) - 1, 0, levels.size() - 1));
    }

    @Override
    public final int minStairsDown() {
        return 2;
    }

    @Override
    public final int maxStairsDown() {
        return 4;
    }

    @Override
    public int hoard() {
        return 4;
    }

    @Override
    public final double squareMetresPerMob() {
        return 190.0;
    }

    @Override
    public final double minFloorArea() {
        return 150.0;
    }

    /** More than in the main dungeon: a wing is a detour. */
    @Override
    public final double squareMetresPerFind() {
        return 220.0;
    }

    @Override
    public final Map<Rarity, List<String>> mobs() {
        Map<Rarity, List<String>> mobs = new HashMap<>(natives());
        Set<String> natives = mobs.values().stream().flatMap(List::stream).collect(Collectors.toSet());
        Map<Rarity, List<String>> all = new MainDungeon().mobs();
        mobs.put(Rarity.STRAY, Stream.of(Rarity.values()).flatMap(rarity -> all.getOrDefault(rarity, List.of())
                .stream()).filter(species -> !natives.contains(species)).toList());
        return mobs;
    }

    @Override
    public final Map<Rarity, List<Find>> finds() {
        Map<String, Find> all = MainDungeonFinds.FINDS.values().stream().flatMap(List::stream)
                .collect(Collectors.toMap(Find::prototype, find -> find));
        return loot().entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                rarity -> rarity.getValue().stream().map(item -> Check.of("loot: " + item).required(all.get(item)))
                        .toList()));
    }
}
