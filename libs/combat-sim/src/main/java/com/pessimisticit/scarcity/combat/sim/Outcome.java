package com.pessimisticit.scarcity.combat.sim;

/**
 * How one {@link Duel} went.
 *
 * @param time the game time it ended at: a death, or the time limit
 */
record Outcome(Winner winner, double time, Side left, Side right) {

    enum Winner { LEFT, RIGHT, NONE }

    /** One fighter's blows: how many, how many hit, and the damage its hits drew (before the target's hp ran out). */
    static final class Side {
        private int blows;
        private int hits;
        private double damage;

        void blow(boolean hit) {
            blows++;
            if (hit) {
                hits++;
            }
        }

        void damage(double drawn) {
            damage += drawn;
        }

        int blows() {
            return blows;
        }

        int hits() {
            return hits;
        }

        double damage() {
            return damage;
        }
    }
}
