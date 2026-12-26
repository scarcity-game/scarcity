package com.pessimisticit.scarcity.combat.sim;

import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Growth;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Skills;
import com.pessimisticit.scarcity.world.model.mob.Mobs;
import com.pessimisticit.scarcity.world.model.rules.Kit;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * A creature of the game, by its species: made as a den makes it ({@code spawn-make}), with its own kit drawn, so the
 * simulation fights what the game spawns. Its values are the species'; none are written in the roster.
 *
 * @param species the mob's prototype name, such as {@code orc-warrior} ({@link Mobs})
 */
record Foe(String species) implements Combatant {

    Foe {
        Check.of("species").text(species);
        if (Mobs.standard().prototype(species).isEmpty()) {
            throw new IllegalArgumentException("creatures: no species " + species);
        }
    }

    /** The species' prototype: the values every one of it is varied around. */
    Creature prototype() {
        return (Creature) Prototypes.standard().get(species);
    }

    @Override
    public String name() {
        return prototype().name();
    }

    @Override
    public double level() {
        return prototype().attributes().level();
    }

    /**
     * As {@code spawn-make} makes a mob: radius, mass, attributes, natural weapon, natural armour and skills (each
     * above 0) drawn around the species' ({@link Draws#vary}, unlogged), its hp the species' times its toughness
     * factor ({@link Growth#toughenedAtMaking}); then its kit
     * ({@link Kit#draw}), equipped where it fits. It has no blood (a bleed would only add stains) and only
     * {@code strike} to do. Its speed and hp per level are not drawn: they play no part in a fight.
     */
    @Override
    public Made make(String id, int firstItem, Controller controller, RandomGenerator rng) {
        Creature base = prototype();
        Entity entity = base.withRadius(varied(rng, base.radius())).withMass(varied(rng, base.mass()));
        entity = entity.withAttributes(base.attributes().vary(rng));
        Creature drawn = ((Creature) entity).withNaturalWeaponVaried(rng).withNaturalProtectionVaried(rng)
                .withBloodColor(null);
        entity = new Growth(drawn.withSkills(new Skills(drawn.skills()).varied(rng))).toughenedAtMaking()
                .withActions(List.of(Strike.NAME))
                .withBehaviour(null).withController(controller).<Entity>withId(id).withVersion(1);
        Creature creature = (Creature) entity;
        Gear gear = Gear.of(Kit.draw(rng, creature), firstItem);
        return new Made(gear.fitted(creature), gear);
    }

    private static double varied(RandomGenerator rng, double value) {
        return new Draws(rng).vary(value, Draws.VARIATION).value();
    }
}
