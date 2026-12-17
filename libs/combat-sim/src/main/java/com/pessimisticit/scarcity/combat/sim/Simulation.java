package com.pessimisticit.scarcity.combat.sim;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * Every matchup of {@code roster}, fought {@code fights} times each, and its {@link Report}. Deterministic: the same
 * roster, count and seed give the same report.
 */
public record Simulation(Roster roster, int fights, long seed) {

    /** The seed of the committed report. */
    public static final long SEED = 238L;

    public String report() {
        return new Report(roster, run(), fights, seed).markdown();
    }

    /** Each matchup's tally, in the roster's order; each matchup draws from its own split of the seed. */
    Map<Matchup, Tally> run() {
        SplittableRandom root = new SplittableRandom(seed);
        Map<Matchup, Tally> tallies = new LinkedHashMap<>();
        for (Matchup matchup : roster.matchups()) {
            SplittableRandom rng = root.split();
            Duel duel = new Duel(matchup);
            Tally tally = new Tally(fights);
            for (int i = 0; i < fights; i++) {
                tally.add(duel.fight(rng));
            }
            tallies.put(matchup, tally);
        }
        return tallies;
    }
}
