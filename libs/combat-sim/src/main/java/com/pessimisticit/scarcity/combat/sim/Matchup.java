package com.pessimisticit.scarcity.combat.sim;

/**
 * One pairing to fight many times: {@code left} against {@code right}.
 *
 * @param row the report's row: the fighter's level, or the left creature's species
 * @param loadout the fighter's loadout; null for a creature
 * @param column the right creature's species
 * @param target the P(left wins) to aim for; null for none
 */
record Matchup(Kind kind, String row, String loadout, String column, Combatant left, Combatant right, Double target) {

    enum Kind { FIGHTER, CREATURE }

    /** The character {@code build} against {@code foe}, outside the report's matrices. */
    static Matchup unlisted(FighterBuild build, Foe foe) {
        return new Matchup(Kind.FIGHTER, Roster.levelKey(build.level()), build.loadout(), foe.species(), build, foe,
                null);
    }

    /** For the details table: {@code human fighter level 1 (starter) vs goblin}. */
    String label() {
        return kind == Kind.FIGHTER
                ? left.name() + " " + row + " (" + loadout + ") vs " + right.name()
                : left.name() + " vs " + right.name();
    }
}
