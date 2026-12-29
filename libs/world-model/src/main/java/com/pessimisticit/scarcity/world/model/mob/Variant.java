package com.pessimisticit.scarcity.world.model.mob;

import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Progression;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * One mob of a species, of its own level and build (docs/creatures.md, "Variants"): what a level is populated with.
 *
 * @param species the species' prototype
 * @param level its level, which its other values follow ({@link Species#atLevel})
 */
public record Variant(Species species, double level, Build build) {

    /** The least and the most a mob's level is of its species': beyond them the species would say nothing. */
    public static final double LEAST = 0.6;
    public static final double MOST = 1.6;

    /** How far a mob's level is drawn from its species' toward the one its floor is meant for, on a log scale. */
    private static final double PULL = 0.5;

    /** The sd of its level about that, on a log scale. */
    private static final double SPREAD = 0.15;

    private static final double WEAK = 0.8;
    private static final double STRONG = 1.25;
    private static final double MIGHTY = 1.45;

    public Variant {
        Check.of("species").required(species);
        Check.of("level").positive(level);
        Check.of("build").required(build);
    }

    /** One just as its species is. */
    public static Variant usual(Species species) {
        return new Variant(species, species.attributes().level(), Build.USUAL);
    }

    /**
     * One of {@code species} for a floor meant for the level {@code meant}, unlogged: its level about halfway from its
     * species' to that one, then its build, a usual one if a huge one's radius would be more than {@code maxRadius}.
     */
    public static Variant draw(RandomGenerator rng, Species species, double meant, double maxRadius) {
        double own = species.attributes().level();
        double least = Math.log(LEAST);
        double most = Math.log(Math.min(MOST, Progression.MAX_LEVEL / own));
        double mean = Math.clamp(PULL * Math.log(meant / own), least, most);
        double level = own * Math.exp(new Draws(rng).truncatedGaussian(mean, SPREAD, least, most).value());
        Build build = Build.values()[new Draws(rng).categorical(
                Stream.of(Build.values()).map(Build::chance).toList()).value()];
        Variant drawn = new Variant(species, level, build);
        return drawn.radius() <= maxRadius ? drawn : new Variant(species, level, Build.USUAL);
    }

    /** The mean radius of such a mob: each one's varies about it. */
    public double radius() {
        return build.size() * species.radius();
    }

    /** What it is called: {@code strong huge goblin}, or just {@code goblin} when little sets it apart. */
    public String name() {
        return Stream.of(strength(), build.word(), species.name()).filter(word -> !word.isEmpty())
                .collect(Collectors.joining(" "));
    }

    private String strength() {
        double ratio = level / species.attributes().level();
        if (ratio <= WEAK) {
            return "weak";
        }
        if (ratio < STRONG) {
            return "";
        }
        return ratio < MIGHTY ? "strong" : "mighty";
    }

    /** What a new mob of it is made from, each of its values varied: the prototype, scaled and named. */
    public Species entity() {
        return (Species) build.applied(species.atLevel(level)).withName(name());
    }

    /** The experience its death is worth. */
    public double worth() {
        return new Progression(level).worth(species.challenge(), entity().speed());
    }
}
