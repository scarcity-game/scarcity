package com.pessimisticit.scarcity.world.model.mob;

import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Content;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.WornEnchantment;
import java.util.List;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * One mob of a species, of its own level and build (docs/creatures.md, "Variants"): what a level is populated with.
 *
 * @param species the species' prototype
 * @param level its level, which its other values follow ({@link Species#atLevel})
 * @param mobEnchantment its own enchantment; null for none
 */
public record Variant(Species species, double level, Build build, MobEnchantment mobEnchantment) {

    /** How far a mob's level is drawn from its species' toward the one its floor is meant for, on a log scale. */
    private static final double PULL = 0.5;

    /** The sd of its level about that, as a share of the whole range, on a log scale. */
    private static final double SPREAD = 0.15;

    /** How far toward the end of the range its level is for its name to say so, on a log scale. */
    private static final double WORTH_A_WORD = 0.45;
    private static final double MIGHTY = 0.8;

    public Variant {
        Check.of("species").required(species);
        Check.of("level").positive(level);
        Check.of("build").required(build);
    }

    /** One just as its species is. */
    public static Variant usual(Species species) {
        return new Variant(species, species.attributes().level(), Build.USUAL, null);
    }

    /**
     * One of {@code species} for a floor meant for the level {@code meant}, unlogged: its level about halfway from its
     * species' to that one, then its build, a usual one if a huge one's radius would be more than {@code maxRadius},
     * then whether it is enchanted, with the chance {@code enchanted}, and how.
     */
    public static Variant draw(RandomGenerator rng, Species species, double meant, double maxRadius,
            double enchanted) {
        double own = species.attributes().level();
        double least = Math.log(species.leastLevel() / own);
        double most = Math.log(species.mostLevel() / own);
        double mean = Math.clamp(PULL * Math.log(meant / own), least, most);
        double level = own * Math.exp(
                new Draws(rng).truncatedGaussian(mean, SPREAD * (most - least), least, most).value());
        Build build = Build.values()[new Draws(rng).categorical(
                Stream.of(Build.values()).map(Build::chance).toList()).value()];
        Build fitting = build.size() * species.radius() <= maxRadius ? build : Build.USUAL;
        return new Variant(species, level, fitting, enchantment(new Draws(rng), enchanted));
    }

    private static MobEnchantment enchantment(Draws draws, double chance) {
        if (draws.uniform(0.0, 1.0).value() >= chance) {
            return null;
        }
        List<MobEnchantment> kinds = Content.get().mobEnchantments();
        return kinds.get(draws.categorical(kinds.stream().map(kind -> kind.rarity().weight()).toList()).value());
    }

    /** The mean radius of such a mob: each one's varies about it. */
    public double radius() {
        return build.size() * species.radius();
    }

    /** What it is called: {@code strong huge goblin (quick)}, or just {@code goblin} when little sets it apart. */
    public String name() {
        return Stream.of(strength(), build.word(), species.name(),
                mobEnchantment == null ? "" : "(" + mobEnchantment.word() + ")").filter(word -> !word.isEmpty())
                .collect(Collectors.joining(" "));
    }

    private String strength() {
        double off = Math.log(level / species.attributes().level());
        if (off < 0) {
            return off <= WORTH_A_WORD * Math.log(species.leastLevel() / species.attributes().level()) ? "weak" : "";
        }
        double share = off / Math.log(species.mostLevel() / species.attributes().level());
        if (share < WORTH_A_WORD) {
            return "";
        }
        return share < MIGHTY ? "strong" : "mighty";
    }

    /** What a new mob of it is made from, each of its values varied: the prototype, scaled and named. */
    public Species entity() {
        Species made = build.applied(species.atLevel(level));
        Creature enchanted = mobEnchantment == null ? made : made.withEnchantments(
                List.of(WornEnchantment.own(mobEnchantment.enchantment(), mobEnchantment.worth())));
        return (Species) enchanted.withName(name());
    }

    /** The experience its death is worth. */
    public double worth() {
        Species made = entity();
        return new Progression(level).worth(species.challenge() * made.worth(), made.speed());
    }
}
