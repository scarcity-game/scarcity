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
 * One mob of a species, of its own build (docs/creatures.md, "Variants"): what a level is populated with.
 *
 * @param species the species' prototype
 * @param mobEnchantment its own enchantment; null for none
 */
public record Variant(Species species, Build build, MobEnchantment mobEnchantment) {

    public Variant {
        Check.of("species").required(species);
        Check.of("build").required(build);
    }

    /** One just as its species is. */
    public static Variant usual(Species species) {
        return new Variant(species, Build.USUAL, null);
    }

    /**
     * One of {@code species}, unlogged: its build, a usual one if a huge one's radius would be more than
     * {@code maxRadius}, then whether it is enchanted, with the chance {@code enchanted}, and how.
     */
    public static Variant draw(RandomGenerator rng, Species species, double maxRadius, double enchanted) {
        Build build = Build.values()[new Draws(rng).categorical(
                Stream.of(Build.values()).map(Build::chance).toList()).value()];
        Build fitting = build.size() * species.radius() <= maxRadius ? build : Build.USUAL;
        return new Variant(species, fitting, enchantment(new Draws(rng), enchanted));
    }

    private static MobEnchantment enchantment(Draws draws, double chance) {
        if (draws.uniform(0.0, 1.0).value() >= chance) {
            return null;
        }
        List<MobEnchantment> kinds = Content.get().mobEnchantments();
        return kinds.get(draws.categorical(kinds.stream().map(kind -> kind.rarity().weight()).toList()).value());
    }

    /** Its species' level: every mob of a species has it. */
    public double level() {
        return species.attributes().level();
    }

    /** The mean radius of such a mob: each one's varies about it. */
    public double radius() {
        return build.size() * species.radius();
    }

    /** What it is called: {@code huge goblin (quick)}, or just {@code goblin} when little sets it apart. */
    public String name() {
        return Stream.of(build.word(), species.name(),
                mobEnchantment == null ? "" : "(" + mobEnchantment.word() + ")").filter(word -> !word.isEmpty())
                .collect(Collectors.joining(" "));
    }

    /** What a new mob of it is made from: the prototype, scaled and named. */
    public Species entity() {
        Species made = build.applied(species);
        Creature enchanted = mobEnchantment == null ? made : made.withEnchantments(
                List.of(WornEnchantment.own(mobEnchantment.enchantment(), mobEnchantment.worth())));
        return (Species) enchanted.withName(name());
    }

    /** The experience its death is worth. */
    public double worth() {
        Species made = entity();
        return new Progression(level()).worth(species.challenge() * made.worth(), made.speed());
    }
}
