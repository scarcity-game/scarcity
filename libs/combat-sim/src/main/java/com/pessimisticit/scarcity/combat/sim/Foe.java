package com.pessimisticit.scarcity.combat.sim;

import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.mob.Mobs;
import com.pessimisticit.scarcity.world.model.mob.Species;
import com.pessimisticit.scarcity.world.model.mob.Variant;
import com.pessimisticit.scarcity.world.model.rules.Kit;
import com.pessimisticit.scarcity.world.model.rules.Spawned;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * A creature of the game, of a species: made as a den makes it ({@code spawn-make}), with its own kit drawn, so the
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
     * As {@code spawn-make} makes a mob ({@link Spawned}): its radius and mass drawn around the variant's, its hp times
     * its toughness factor; then its kit ({@link Kit#draw}), equipped where it fits. It has no blood (a bleed would
     * only add stains) and only {@code strike} to do.
     */
    @Override
    public Made make(String id, int firstItem, Controller controller, RandomGenerator rng) {
        Entity base = prototype();
        Entity made = new Spawned(rng).varied(
                base.withRadius(new Draws(rng).vary(base.radius(), Draws.VARIATION).value()));
        Entity entity = ((Creature) made).withBloodColor(null).withActions(List.of(Strike.NAME))
                .withBehaviour(null).withController(controller).<Entity>withId(id).withVersion(1);
        Creature creature = (Creature) entity;
        Gear gear = Gear.of(Kit.draw(rng, creature), firstItem);
        return new Made(gear.fitted(creature), gear);
    }
}
