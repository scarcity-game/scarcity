package com.pessimisticit.scarcity.combat.sim;

import com.pessimisticit.scarcity.world.model.mob.Build;
import com.pessimisticit.scarcity.world.model.mob.Mobs;
import com.pessimisticit.scarcity.world.model.mob.Species;
import com.pessimisticit.scarcity.world.model.mob.Variant;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Whether a mob of another level or build is as hard for its level as its species is: experience takes that for
 * granted, as {@code challenge} is the species'.
 */
record Variants(Roster roster, long seed) {

    private static final int FIGHTS = 200;

    /** One way to differ, of any species. */
    private record Way(String name, Function<Species, Variant> of) {

        static Way level(double times) {
            return new Way(String.format(Locale.ROOT, "%.1f x its species' level", times), species ->
                    new Variant(species, times * species.attributes().level(), Build.USUAL));
        }

        static Way build(Build build) {
            return new Way(build.word(), species -> new Variant(species, species.attributes().level(), build));
        }
    }

    String markdown() {
        StringBuilder text = new StringBuilder("""

                ## Mobs of another level or build

                Their challenge (`docs/creatures.md`, "Experience") over their species', measured alike, for every
                species of level 2 or more: 100% is as hard for its level, which its experience takes for granted.

                | a mob | a tenth are below | half | a tenth are above |
                |---|---|---|---|
                """);
        List.of(Way.level(Variant.LEAST), Way.level(0.8), Way.level(1.25), Way.level(Variant.MOST),
                Way.build(Build.HUGE), Way.build(Build.TINY)).forEach(way -> text.append(row(way)));
        return text.toString();
    }

    private String row(Way way) {
        Challenge challenge = new Challenge(roster, FIGHTS, seed);
        List<Double> ratios = Mobs.standard().all().values().parallelStream()
                .filter(species -> species.attributes().level() >= 2.0 && species.challenge() > Challenge.LEAST)
                .map(species -> challenge.of(new Foe(way.of().apply(species))) / species.challenge())
                .sorted().toList();
        return String.format(Locale.ROOT, "| %s | %.0f%% | %.0f%% | %.0f%% |%n", way.name(), at(ratios, 0.1),
                at(ratios, 0.5), at(ratios, 0.9));
    }

    private static double at(List<Double> sorted, double share) {
        return 100 * sorted.get((int) (share * (sorted.size() - 1)));
    }
}
