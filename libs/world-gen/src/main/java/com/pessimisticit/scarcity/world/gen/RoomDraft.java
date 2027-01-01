package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * Draws the {@link Rooms} of a fortress: a hall of the rings round the middle hexagon, and round it one room to each
 * side of the patch, from corner to corner so that its walls run along the lattice. A deep room may be cut into an
 * antechamber and the room behind it, and two rooms side by side may be one long one. Doors lead from the hall to every
 * room beside it, to the rooms behind them, and here and there from a room to its neighbour.
 */
final class RoomDraft {

    /** The fewest rooms round the hall. */
    private static final int LEAST_ROOMS = 4;
    /** How far beyond the outer wall's face a whole hexagon's centre is at least, in edges: its apothem. */
    private static final double WHOLE = 0.86;
    /** The fewest whole hexagons a room has. */
    private static final int LEAST_TILES = 3;
    /** The rings a room must have to be cut in two. */
    private static final int DEEP = 3;
    private static final double SPLIT = 0.5;
    private static final double MERGE = 0.3;
    private static final double LOOP = 0.3;

    private final Hexes hexes;
    private final Patch patch;
    /** Every hexagon with its centre in the patch. */
    private final List<Hexes.Hex> tiles;
    /** Those with floor all over: clear of the outer wall. */
    private final Set<Hexes.Hex> whole;
    /** The rings of the hall, and of all the tiles of a regular patch. */
    private final int hall;
    private final int rings;

    RoomDraft(Hexes hexes, Patch patch, int rings) {
        this.hexes = hexes;
        this.patch = patch;
        this.tiles = hexes.inside(patch, 0.0);
        this.whole = Set.copyOf(hexes.inside(patch, (Fortress.WALL + WHOLE) * hexes.edge()));
        this.rings = rings;
        this.hall = rings >= 5 ? 2 : 1;
    }

    /** Two rooms beside each other, the lower number first. */
    private record Pair(int low, int high) {

        static Pair of(int first, int second) {
            return new Pair(Math.min(first, second), Math.max(first, second));
        }
    }

    Rooms draw(Chance chance) {
        Map<Hexes.Hex, Integer> labels = labels(chance);
        absorbClosets(labels);
        Map<Hexes.Hex, Integer> rooms = numbered(labels);
        return new Rooms(rooms, doors(rooms, chance));
    }

    /** Each tile's label: 0 in the hall, else twice its sector and one, and one more behind an antechamber. */
    private Map<Hexes.Hex, Integer> labels(Chance chance) {
        int sectors = patch.corners().size();
        boolean[] split = new boolean[sectors];
        for (int sector = 0; sector < sectors; sector++) {
            split[sector] = rings - hall >= DEEP && chance.bernoulli(SPLIT);
        }
        int[] into = merges(split, chance);
        Map<Hexes.Hex, Integer> labels = new LinkedHashMap<>();
        for (Hexes.Hex tile : tiles) {
            int sector = tile.ring() <= hall ? 0 : sector(tile);
            boolean behind = split[sector] && tile.ring() > hall + 1;
            labels.put(tile, tile.ring() <= hall ? Rooms.HALL : 2 * into[sector] + (behind ? 2 : 1));
        }
        return labels;
    }

    /**
     * Gives a joined part of one label too small to be a room to the room beside it; the hall takes only what has no
     * other neighbour.
     */
    private void absorbClosets(Map<Hexes.Hex, Integer> labels) {
        boolean changed = true;
        while (changed) {
            changed = false;
            Map<Hexes.Hex, Integer> rooms = numbered(labels);
            for (Hexes.Hex tile : List.copyOf(rooms.keySet())) {
                int room = rooms.get(tile);
                List<Hexes.Hex> part = rooms.keySet().stream().filter(other -> rooms.get(other) == room).toList();
                Optional<Hexes.Hex> beside = part.stream().flatMap(each -> each.neighbours().stream())
                        .filter(other -> labels.containsKey(other) && rooms.get(other) != room)
                        .min(Comparator.comparingInt((Hexes.Hex other) -> labels.get(other) == Rooms.HALL ? 1 : 0));
                if (part.stream().filter(whole::contains).count() < LEAST_TILES && beside.isPresent()) {
                    int label = labels.get(beside.get());
                    part.forEach(each -> labels.put(each, label));
                    changed = true;
                    break;
                }
            }
        }
    }

    /** The sector each sector's tiles count to: its own, or the one before it when the two are one room. */
    private int[] merges(boolean[] split, Chance chance) {
        int sectors = split.length;
        int[] into = IntStream.range(0, sectors).toArray();
        int left = sectors;
        for (int sector = 1; sector < sectors; sector++) {
            boolean may = left > LEAST_ROOMS && !split[sector] && !split[sector - 1] && into[sector - 1] == sector - 1;
            if (may && chance.bernoulli(MERGE)) {
                into[sector] = sector - 1;
                left--;
            }
        }
        return into;
    }

    /** Which side's sector, from corner to corner, the tile is in; one on a corner's ray starts its sector. */
    private int sector(Hexes.Hex tile) {
        Position anchor = hexes.anchor();
        int sectors = patch.corners().size();
        double turn = anchor.angleTo(hexes.centre(tile)) - anchor.angleTo(patch.corners().getFirst());
        double share = turn / (2 * Math.PI);
        return (int) Math.floor((share - Math.floor(share)) * sectors + 1e-6) % sectors;
    }

    /** The rooms the labels make: each joined part of one label, numbered from the hall outwards as they come. */
    private Map<Hexes.Hex, Integer> numbered(Map<Hexes.Hex, Integer> labels) {
        List<Hexes.Hex> order = labels.keySet().stream()
                .sorted(Comparator.comparingInt((Hexes.Hex tile) -> labels.get(tile) == Rooms.HALL ? 0 : 1)
                        .thenComparingInt(Hexes.Hex::ring).thenComparingInt(Hexes.Hex::j)
                        .thenComparingInt(Hexes.Hex::i))
                .toList();
        Map<Hexes.Hex, Integer> rooms = new LinkedHashMap<>();
        int next = 0;
        for (Hexes.Hex start : order) {
            if (!rooms.containsKey(start)) {
                flood(start, labels, rooms, next++);
            }
        }
        return rooms;
    }

    private static void flood(Hexes.Hex start, Map<Hexes.Hex, Integer> labels, Map<Hexes.Hex, Integer> rooms,
            int room) {
        Deque<Hexes.Hex> queue = new ArrayDeque<>(List.of(start));
        rooms.put(start, room);
        while (!queue.isEmpty()) {
            Hexes.Hex tile = queue.poll();
            for (Hexes.Hex next : tile.neighbours()) {
                if (labels.containsKey(next) && !rooms.containsKey(next) && labels.get(next).equals(labels.get(tile))) {
                    rooms.put(next, room);
                    queue.add(next);
                }
            }
        }
    }

    private Set<Rooms.Door> doors(Map<Hexes.Hex, Integer> rooms, Chance chance) {
        Map<Pair, List<Rooms.Door>> walls = walls(rooms);
        Set<Pair> opened = new HashSet<>();
        Set<Integer> reached = new HashSet<>(List.of(Rooms.HALL));
        walls.keySet().stream().filter(pair -> pair.low() == Rooms.HALL).forEach(pair -> {
            opened.add(pair);
            reached.add(pair.high());
        });
        reach(walls, opened, reached, chance);
        walls.keySet().stream().filter(pair -> !opened.contains(pair)).toList().forEach(pair -> {
            if (chance.bernoulli(LOOP)) {
                opened.add(pair);
            }
        });
        Set<Rooms.Door> doors = new HashSet<>();
        opened.forEach(pair -> doors.add(walls.get(pair).get(walls.get(pair).size() / 2)));
        return doors;
    }

    /** Opens walls from rooms the hall leads to into rooms it doesn't, until it leads to every one. */
    private static void reach(Map<Pair, List<Rooms.Door>> walls, Set<Pair> opened, Set<Integer> reached,
            Chance chance) {
        List<Pair> ways = walls.keySet().stream()
                .filter(pair -> reached.contains(pair.low()) != reached.contains(pair.high())).toList();
        while (!ways.isEmpty()) {
            Pair way = ways.get(chance.index(ways.size()));
            opened.add(way);
            reached.add(way.low());
            reached.add(way.high());
            ways = walls.keySet().stream()
                    .filter(pair -> reached.contains(pair.low()) != reached.contains(pair.high())).toList();
        }
    }

    /** The squares between each two rooms' whole hexagons, by the pair, in the tiles' order. */
    private Map<Pair, List<Rooms.Door>> walls(Map<Hexes.Hex, Integer> rooms) {
        Map<Pair, List<Rooms.Door>> walls = new LinkedHashMap<>();
        Map<Hexes.Hex, Integer> seen = new HashMap<>();
        for (Hexes.Hex tile : rooms.keySet().stream().filter(whole::contains).toList()) {
            for (Hexes.Hex next : tile.neighbours()) {
                if (seen.containsKey(next) && !seen.get(next).equals(rooms.get(tile))) {
                    walls.computeIfAbsent(Pair.of(rooms.get(tile), seen.get(next)), _ -> new ArrayList<>())
                            .add(new Rooms.Door(next, tile));
                }
            }
            seen.put(tile, rooms.get(tile));
        }
        return walls;
    }
}
