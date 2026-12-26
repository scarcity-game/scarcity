package com.pessimisticit.scarcity.combat.sim;

import com.pessimisticit.scarcity.codex.item.PotionOfAccuracy;
import com.pessimisticit.scarcity.codex.item.PotionOfBerserkRage;
import com.pessimisticit.scarcity.codex.item.PotionOfCleaving;
import com.pessimisticit.scarcity.codex.item.PotionOfDodging;
import com.pessimisticit.scarcity.codex.item.PotionOfHaste;
import com.pessimisticit.scarcity.codex.item.PotionOfHealing;
import com.pessimisticit.scarcity.codex.item.PotionOfRegeneration;
import com.pessimisticit.scarcity.codex.item.PotionOfStoneShell;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.Stream;

/**
 * How far a new character gets on the first floor (#1628): the roster's character as it is made, with its background's
 * gear and no skill points spent, against as many mobs as an average floor has, in groups of one size, with and without
 * the potion it starts with; and what each potion does for its first fight. Between two groups it rests until it is
 * whole ({@link Siege}). Deterministic.
 *
 * @param mobs how many the floor has
 * @param runs characters for each number
 */
record FirstFloor(SpawnTable spawnTable, Roster roster, int mobs, int runs, long seed) {

    private static final List<Integer> GROUPS = List.of(1, 2, 3, 4);

    /** The potions that help in a fight. */
    private static final List<String> POTIONS = List.of(PotionOfHealing.PROTOTYPE, PotionOfRegeneration.PROTOTYPE,
            PotionOfDodging.PROTOTYPE, PotionOfCleaving.PROTOTYPE, PotionOfHaste.PROTOTYPE,
            PotionOfStoneShell.PROTOTYPE, PotionOfBerserkRage.PROTOTYPE, PotionOfAccuracy.PROTOTYPE);

    /** What became of the characters of one row. */
    private record Fate(double beatsFirst, double kills, double clears) {
    }

    String markdown() {
        StringBuilder text = new StringBuilder(String.format(Locale.ROOT, """

                ## How far a new character gets on floor 1

                The %s as it starts, with its background's gear and nothing learnt, against the %d mobs of an average
                first floor in groups of one size: %d characters per row. A whole group is round it at once, and it
                rests until it is whole between two groups. It drinks its potion of healing once it is down to a third
                of its hp. It never runs, throws or finds anything, so a careful player does better.

                - **beats one group**: P(it wins) the first fight.
                - **kills**: how many it kills before it dies, or the floor is empty.
                - **clears**: P(it lives) to the end of the floor.

                | group | beats one group | with its potion | kills | with its potion | clears | with its potion |
                |---|---|---|---|---|---|---|
                """, roster.characterName(), mobs, runs));
        for (int group : GROUPS) {
            Fate without = fate(group, List.of(), mobs);
            Fate with = fate(group, List.of(PotionOfHealing.PROTOTYPE), mobs);
            text.append(String.format(Locale.ROOT, "| %d | %.0f%% | %.0f%% | %.1f | %.1f | %.0f%% | %.0f%% |%n", group,
                    100 * without.beatsFirst(), 100 * with.beatsFirst(), without.kills(), with.kills(),
                    100 * without.clears(), 100 * with.clears()));
        }
        return text.append(potions()).toString();
    }

    /** P(it wins) the first fight with each potion, by the size of the group. */
    private String potions() {
        StringBuilder text = new StringBuilder("""

                ### What a potion does for its first fight

                P(it wins) with one of a potion, drunk before the fight; healing at a third of its hp. Nobody moves, so
                haste is worth more than this in play.

                | potion | 1 mob | 2 mobs | 3 mobs | 4 mobs |
                |---|---|---|---|---|
                """).append(row("none", List.of()));
        for (String potion : POTIONS) {
            text.append(row(ItemPrototypes.standard().get(potion).name(), List.of(potion)));
        }
        return text.toString();
    }

    private String row(String name, List<String> potions) {
        StringBuilder row = new StringBuilder("| ").append(name).append(" |");
        for (int group : GROUPS) {
            row.append(String.format(Locale.ROOT, " %.0f%% |", 100 * fate(group, potions, group).beatsFirst()));
        }
        return row.append('\n').toString();
    }

    private Fate fate(int group, List<String> potions, int until) {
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
            while (siege.alive() && met < until) {
                siege.rest();
                kills += siege.fight(drawn(Math.min(group, until - met), rng));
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
