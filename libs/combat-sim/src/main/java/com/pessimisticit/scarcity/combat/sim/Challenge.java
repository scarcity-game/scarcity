package com.pessimisticit.scarcity.combat.sim;

import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.combat.Throw;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.mob.Species;
import com.pessimisticit.scarcity.world.model.rules.DrinkAction;
import com.pessimisticit.scarcity.world.model.rules.EquipAction;
import com.pessimisticit.scarcity.world.model.rules.Kit;
import com.pessimisticit.scarcity.world.model.rules.PickUp;
import com.pessimisticit.scarcity.world.model.rules.Sleep;
import com.pessimisticit.scarcity.world.model.rules.Traverse;
import com.pessimisticit.scarcity.world.model.rules.Yell;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.Stream;

/**
 * How hard each species is for the roster's character of the same level: the share of its hp a fight costs the
 * character, over the share it costs the mob. So 0.1 is a mob that takes a tenth of its hp for each kill, 1 an equal,
 * and 3 one that would kill three characters before it died. Unlike a win rate, it still tells mobs apart that always
 * win or always lose. Species write it in their profile ({@link Species#challenge}), and their experience is a
 * multiple of it ({@link Progression#worth}).
 *
 * <p>A species is measured from its own seed, so another's change leaves its value alone.
 *
 * @param fights the fights against each of the two characters nearest its level
 */
record Challenge(Roster roster, int fights, long seed) {

    /** The least there is, for a mob that can't hurt anyone: no kill is worth nothing. */
    static final double LEAST = 0.01;

    /** What a mob's challenge is written to: more digits than the fights tell. */
    private static final MathContext DIGITS = new MathContext(2);

    /**
     * The actions whose part in a fight is known: those a {@link Duel} fights with ({@link Brawling}), and those that
     * hurt no one. A mob that can take any other, by itself or by what its kit may give it, can't be measured until its
     * duel uses it.
     */
    static final Set<String> KNOWN = Set.of(Strike.NAME, Throw.NAME, EquipAction.NAME, DrinkAction.NAME, "step", "wait",
            Traverse.NAME, PickUp.NAME, Yell.NAME, Sleep.NAME);

    /** @throws IllegalArgumentException if the species can do something a duel doesn't */
    double of(String species) {
        return of(new Foe(species));
    }

    /** The same of one variant of a species. */
    double of(Foe foe) {
        String species = foe.species();
        Stream.concat(foe.prototype().actions().stream(), Kit.of(species).stream()
                .flatMap(piece -> ItemPrototypes.standard().get(piece.item().prototype()).offered().stream()))
                .filter(action -> !KNOWN.contains(action)).findFirst().ifPresent(action -> {
                    throw new IllegalArgumentException(species + ": no duel uses its action " + action);
                });
        if (!foe.prototype().actions().contains(Strike.NAME)) {
            return LEAST;
        }
        SplittableRandom rng = new SplittableRandom(seed + species.hashCode());
        double level = Math.max(Progression.START, foe.level());
        int below = (int) Math.floor(level);
        double measured = against(foe, below, rng);
        if (level > below) {
            measured += (level - below) * (against(foe, below + 1, rng) - measured);
        }
        return Math.max(LEAST, new BigDecimal(measured).round(DIGITS).doubleValue());
    }

    private double against(Foe foe, int level, SplittableRandom rng) {
        Duel duel = new Duel(Matchup.unlisted(roster.fighterAt(level), foe));
        Tally tally = new Tally(fights);
        for (int fight = 0; fight < fights; fight++) {
            tally.add(duel.fight(rng));
        }
        return tally.lost(0) / tally.lost(1);
    }
}
