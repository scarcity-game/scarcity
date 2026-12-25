package com.pessimisticit.scarcity.combat.sim;

import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.Stream;

/**
 * How far a new character gets on the first floor (#1628): the roster's character as it is made, with its background's
 * gear and no skill points spent, against as many mobs as an average floor has, in groups of one size, with and without
 * the potions it starts with. Between two groups it rests until it is whole ({@link Siege}). Deterministic.
 *
 * @param mobs how many the floor has
 * @param runs characters for each row
 */
record FirstFloor(SpawnTable spawnTable, Roster roster, int mobs, int runs, long seed) {

    private static final List<Integer> GROUPS = List.of(1, 2, 3, 4);

    /** What became of the characters of one row. */
    private record Fate(double beatsFirst, double kills, double clears) {
    }

    String markdown() {
        StringBuilder text = new StringBuilder(String.format(Locale.ROOT, """

                ## How far a new character gets on floor 1

                The %s as it starts, with its background's gear and nothing learnt, against the %d mobs of an average
                first floor in groups of one size: %d characters per row. A whole group is round it at once, and it
                rests until it is whole between two groups. It drinks once it is down to a third of its hp. It never
                runs, throws or finds anything, so a careful player does better.

                - **beats one group**: P(it wins) the first fight.
                - **kills**: how many it kills before it dies, or the floor is empty.
                - **clears**: P(it lives) to the end of the floor.

                | group | beats one group | with its potion | kills | with its potion | clears | with its potion |
                |---|---|---|---|---|---|---|
                """, roster.characterName(), mobs, runs));
        for (int group : GROUPS) {
            Fate without = fate(group, false);
            Fate with = fate(group, true);
            text.append(String.format(Locale.ROOT, "| %d | %.0f%% | %.0f%% | %.1f | %.1f | %.0f%% | %.0f%% |%n", group,
                    100 * without.beatsFirst(), 100 * with.beatsFirst(), without.kills(), with.kills(),
                    100 * without.clears(), 100 * with.clears()));
        }
        return text.toString();
    }

    private Fate fate(int group, boolean potions) {
        FighterBuild build = new FighterBuild(roster.character(), 1.0, "start", null, Map.of());
        // The same seed with and without: the same characters meet the same mobs.
        SplittableRandom root = new SplittableRandom(seed + group);
        int beaten = 0;
        int cleared = 0;
        int kills = 0;
        for (int run = 0; run < runs; run++) {
            SplittableRandom rng = root.split();
            Siege siege = new Siege(build, potions, rng);
            int met = 0;
            while (siege.alive() && met < mobs) {
                siege.rest();
                kills += siege.fight(drawn(Math.min(group, mobs - met), rng));
                beaten += met == 0 && siege.alive() ? 1 : 0;
                met += group;
            }
            cleared += siege.alive() ? 1 : 0;
        }
        return new Fate((double) beaten / runs, (double) kills / runs, (double) cleared / runs);
    }

    private List<Foe> drawn(int count, SplittableRandom rng) {
        return Stream.generate(() -> new Foe(spawnTable.draw(rng, 0, Double.POSITIVE_INFINITY))).limit(count).toList();
    }
}
