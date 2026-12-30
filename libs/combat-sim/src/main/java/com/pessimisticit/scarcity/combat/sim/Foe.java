package com.pessimisticit.scarcity.combat.sim;

import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Growth;
import com.pessimisticit.scarcity.world.model.Skills;
import com.pessimisticit.scarcity.world.model.mob.Mobs;
import com.pessimisticit.scarcity.world.model.mob.Species;
import com.pessimisticit.scarcity.world.model.mob.Variant;
import com.pessimisticit.scarcity.world.model.rules.Kit;
import com.pessimisticit.scarcity.world.model.rules.Spawned;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * A creature of the game, of a species: made as the game makes it ({@link Spawned}), with its own kit drawn, so the
 * simulation fights what the game spawns. Its values are the species'; none are written in the roster.
 *
 * @param variant which of its species
 */
record Foe(Variant variant) implements Combatant {

    /** A usual one of {@code species}: the mob's prototype name, such as {@code orc-warrior} ({@link Mobs}). */
    Foe(String species) {
        this(Variant.usual(Mobs.standard().prototype(Check.of("species").text(species)).orElseThrow(
                () -> new IllegalArgumentException("creatures: no species " + species))));
    }

    String species() {
        return variant.species().prototype();
    }

    /** The values every one of it is varied around. */
    Species prototype() {
        return variant.entity();
    }

    @Override
    public String name() {
        return variant.name();
    }

    @Override
    public double level() {
        return variant.level();
    }

    /**
     * As a level makes a mob: its level and what follows it, radius, mass, attributes, natural weapon,
     * natural armour and skills (each above 0) drawn around the variant's ({@link Draws#vary}, unlogged), its hp times
     * its toughness factor ({@link Growth#toughenedAtMaking}); then its kit
     * ({@link Kit#draw}), equipped where it fits. It has no blood (a bleed would only add stains) and only
     * {@code strike} and {@code step} to do, beside what its items let it do. Its speed and hp per level are not drawn:
     * the one only takes it to its foe, the other plays no part in a fight.
     */
    @Override
    public Made make(String id, int firstItem, Controller controller, RandomGenerator rng) {
        Creature base = prototype().withLevelVaried(rng);
        Entity entity = base.withRadius(varied(rng, base.radius())).withMass(varied(rng, base.mass()));
        entity = new Growth(entity).withAttributes(base.attributes().vary(rng));
        Creature drawn = ((Creature) entity).withNaturalWeaponVaried(rng).withNaturalProtectionVaried(rng)
                .withBloodColor(null);
        entity = new Growth(drawn.withSkills(new Skills(drawn.skills()).varied(rng))).toughenedAtMaking()
                .withActions(List.of(Strike.NAME, Step.INSTANCE.name()))
                .withBehaviour(null).withController(controller).<Entity>withId(id).withVersion(1);
        Creature creature = (Creature) entity;
        Gear gear = Gear.of(Kit.draw(rng, creature), firstItem);
        return new Made(gear.fitted(creature), gear);
    }

    private static double varied(RandomGenerator rng, double value) {
        return new Draws(rng).vary(value, Draws.VARIATION).value();
    }
}
