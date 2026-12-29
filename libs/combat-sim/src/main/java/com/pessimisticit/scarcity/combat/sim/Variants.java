package com.pessimisticit.scarcity.combat.sim;

import com.pessimisticit.scarcity.world.model.Content;
import com.pessimisticit.scarcity.world.model.mob.Build;
import com.pessimisticit.scarcity.world.model.mob.MobEnchantment;
import com.pessimisticit.scarcity.world.model.mob.Mobs;
import com.pessimisticit.scarcity.world.model.mob.Species;
import com.pessimisticit.scarcity.world.model.mob.Variant;
import com.pessimisticit.scarcity.world.model.rules.DungeonBranch;
import com.pessimisticit.scarcity.world.model.rules.FloorPlan;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Whether a mob of another level or build is as hard for its level as its species is: experience takes that for
 * granted, as {@code challenge} is the species'.
 */
record Variants(Roster roster, int fights, long seed) {

    /** As many as tell: there are a lot of mobs. */
    static final int MOST_FIGHTS = 200;

    /**
     * One way to differ, of any species.
     *
     * @param toward how far its level is from its species' toward the highest it has, 1 being there; below 0 toward the
     * lowest
     */
    private record Way(String name, double toward, Build build, MobEnchantment mobEnchantment) {

        Way(String name, double toward, Build build) {
            this(name, toward, build, null);
        }

        /** What its enchantment multiplies its experience by. */
        double worth() {
            return mobEnchantment == null ? 1.0 : mobEnchantment.worth();
        }

        Variant of(Species species) {
            double own = species.attributes().level();
            double end = toward < 0 ? species.leastLevel() : species.mostLevel();
            return new Variant(species, own + Math.abs(toward) * (end - own), build, mobEnchantment);
        }
    }

    String markdown() {
        StringBuilder text = new StringBuilder("""

                ## Mobs of another level or build, and enchanted ones

                Their challenge (`docs/creatures.md`, "Experience") over their species', measured alike, for every
                species of level 2 or more: 100% is as hard for its level, which its experience takes for granted; an
                enchanted one is by its `worth` harder.

                | a mob | a tenth are below | half | a tenth are above |
                |---|---|---|---|
                """);
        List.of(new Way("of the lowest level its species has", -1.0, Build.USUAL),
                new Way("halfway there", -0.5, Build.USUAL),
                new Way("halfway to the highest", 0.5, Build.USUAL),
                new Way("of the highest", 1.0, Build.USUAL),
                new Way(Build.HUGE.word(), 0.0, Build.HUGE),
                new Way(Build.TINY.word(), 0.0, Build.TINY)).forEach(way -> text.append(row(way)));
        Stream.concat(Content.get().mobEnchantments().stream(), planned()).forEach(kind -> text.append(row(
                new Way(String.format(Locale.ROOT, "(%s), worth %.2f", kind.word(), kind.worth()), 0.0, Build.USUAL,
                        kind))));
        return text.toString();
    }

    /** Those that only a mob of a crafted floor has. */
    private static Stream<MobEnchantment> planned() {
        return Content.get().branches().stream().filter(DungeonBranch::crafted)
                .flatMap(branch -> branch.plan().all(FloorPlan.Mob.class).stream())
                .map(FloorPlan.Mob::mobEnchantment).filter(Objects::nonNull).distinct();
    }

    private String row(Way way) {
        Challenge challenge = new Challenge(roster, fights, seed);
        List<Double> ratios = Mobs.standard().all().values().parallelStream()
                .filter(species -> species.attributes().level() >= 2.0 && species.challenge() > Challenge.LEAST)
                .map(species -> challenge.of(new Foe(way.of(species))) / species.challenge() / way.worth())
                .sorted().toList();
        return String.format(Locale.ROOT, "| %s | %.0f%% | %.0f%% | %.0f%% |%n", way.name(), at(ratios, 0.1),
                at(ratios, 0.5), at(ratios, 0.9));
    }

    private static double at(List<Double> sorted, double share) {
        return 100 * sorted.get((int) (share * (sorted.size() - 1)));
    }
}
