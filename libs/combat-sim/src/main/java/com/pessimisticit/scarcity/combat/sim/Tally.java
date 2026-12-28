package com.pessimisticit.scarcity.combat.sim;

import java.util.Arrays;

/** Every fight of one matchup, summed: win rates, each side's hit rate and damage per hit, and how long kills take. */
final class Tally {

    private final double[] killTimes;
    private int fights;
    private int kills;
    private int leftWins;
    private int rightWins;
    private final int[] blows;
    private final int[] hits;
    private final double[] damage;
    private final double[] lost;

    Tally(int capacity) {
        killTimes = new double[capacity];
        blows = new int[2];
        hits = new int[2];
        damage = new double[2];
        lost = new double[2];
    }

    void add(Outcome outcome) {
        fights++;
        if (outcome.winner() == Outcome.Winner.LEFT) {
            leftWins++;
        } else if (outcome.winner() == Outcome.Winner.RIGHT) {
            rightWins++;
        }
        if (outcome.winner() != Outcome.Winner.NONE) {
            killTimes[kills++] = outcome.time();
        }
        add(0, outcome.left());
        add(1, outcome.right());
    }

    private void add(int side, Outcome.Side outcome) {
        blows[side] += outcome.blows();
        hits[side] += outcome.hits();
        damage[side] += outcome.damage();
        lost[side] += outcome.lost();
    }

    int fights() {
        return fights;
    }

    int leftWins() {
        return leftWins;
    }

    double leftWinRate() {
        return (double) leftWins / fights;
    }

    double rightWinRate() {
        return (double) rightWins / fights;
    }

    double drawRate() {
        return (double) (fights - leftWins - rightWins) / fights;
    }

    /** P(a blow hits), side 0 the left. */
    double hitRate(int side) {
        return blows[side] == 0 ? Double.NaN : (double) hits[side] / blows[side];
    }

    /** The share of its max hp each fight cost the side, on average, side 0 the left. */
    double lost(int side) {
        return lost[side] / fights;
    }

    /** The mean damage a hit drew, side 0 the left. */
    double damagePerHit(int side) {
        return hits[side] == 0 ? Double.NaN : damage[side] / hits[side];
    }

    /** The {@code quantile} (0 to 1) of the game time a fight that ended in a death took; NaN when none did. */
    double killTime(double quantile) {
        if (kills == 0) {
            return Double.NaN;
        }
        double[] sorted = Arrays.copyOf(killTimes, kills);
        Arrays.sort(sorted);
        return sorted[(int) Math.min(kills - 1, Math.floor(quantile * kills))];
    }
}
