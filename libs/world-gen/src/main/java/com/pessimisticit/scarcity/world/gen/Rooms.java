package com.pessimisticit.scarcity.world.gen;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * How a {@link Fortress}'s hexagons are rooms: {@code of} gives each its room, numbered from 0, the hall; two rooms
 * are apart by the squares and triangles between them, but for the squares of the {@code doors}.
 */
public record Rooms(Map<Hexes.Hex, Integer> of, Set<Door> doors) {

    /** The hall's number. */
    public static final int HALL = 0;

    /** The square between two neighbouring hexagons of different rooms, left open. */
    public record Door(Hexes.Hex first, Hexes.Hex second) {

        /** Whether it joins just these hexagons. */
        boolean joins(List<Hexes.Hex> hexes) {
            return hexes.size() == 2 && hexes.contains(first) && hexes.contains(second);
        }
    }

    public Rooms {
        of = Map.copyOf(of);
        doors = Set.copyOf(doors);
    }

    /** How many rooms there are, the hall among them. */
    public int count() {
        return (int) of.values().stream().distinct().count();
    }

    /** Whether a cell of these hexagons is floor: all of them of one room, or the square of a door. */
    boolean floor(List<Hexes.Hex> hexes) {
        if (hexes.isEmpty() || !of.keySet().containsAll(hexes)) {
            return false;
        }
        return hexes.stream().map(of::get).distinct().count() == 1
                || doors.stream().anyMatch(door -> door.joins(hexes));
    }
}
