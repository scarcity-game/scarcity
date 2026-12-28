package com.pessimisticit.scarcity.combat.sim;

/**
 * How one {@link Duel} went.
 *
 * @param time the game time it ended at: a death, or the time limit
 */
record Outcome(Winner winner, double time, Side left, Side right) {

    enum Winner { LEFT, RIGHT, NONE }

    /**
     * One fighter's blows: how many, how many hit, and the damage its hits drew (before the target's hp ran out); and
     * the share of its own max hp it was missing at the end, 1 when it died.
     */
    static final class Side {
        private int blows;
        private int hits;
        private double damage;
        private final double lost;

        Side(double lost) {
            this.lost = lost;
        }

        void blow(boolean hit) {
            blows++;
            if (hit) {
                hits++;
            }
        }

        void damage(double drawn) {
            damage += drawn;
        }

        double lost() {
            return lost;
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
