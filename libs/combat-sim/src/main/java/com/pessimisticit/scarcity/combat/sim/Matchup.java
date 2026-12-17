package com.pessimisticit.scarcity.combat.sim;

import java.util.List;

/**
 * One pairing to fight many times: {@code left} (wearing {@code loadout}) against {@code right}.
 *
 * @param row the report's row: the fighter's level, or the left creature's key
 * @param loadout the loadout's name; null for a creature
 * @param column the right creature's key
 * @param target the P(left wins) to aim for; null for none
 */
record Matchup(Kind kind, String row, String loadout, String column, Archetype left, List<String> items,
        Archetype right, Double target) {

    enum Kind { FIGHTER, CREATURE }

    Matchup {
        items = List.copyOf(items);
    }

    /** For the details table: {@code fighter level 1 (standard) vs goblin}. */
    String label() {
        return kind == Kind.FIGHTER
                ? left.name() + " " + row + " (" + loadout + ") vs " + right.name()
                : left.name() + " vs " + right.name();
    }
}
