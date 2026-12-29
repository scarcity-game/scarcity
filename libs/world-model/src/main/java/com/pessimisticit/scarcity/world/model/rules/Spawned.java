package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Growth;
import com.pessimisticit.scarcity.world.model.Skills;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.random.RandomGenerator;

/** How the game makes a mob from its prototype, for a den ({@link SpawnMake}) and for a new level alike. */
public final class Spawned {

    private final RandomGenerator rng;
    private final Draws draws;

    /** Makes mobs with what {@code rng} draws. */
    public Spawned(RandomGenerator rng) {
        this.rng = rng;
        this.draws = new Draws(rng);
    }

    /**
     * {@code base} with its level varied, a mob's other values following it ({@link Species#withLevelVaried}); then its
     * mass, speed, other attributes, natural weapon, natural armour, skills and hp per level varied
     * ({@link Draws#vary}, in that order, unlogged), and its hp times its toughness factor
     * ({@link Growth#toughenedAtMaking}). Its radius is the caller's to vary, first, since where it fits depends on it.
     * It keeps its prototype's controller: the intelligence its species names.
     */
    public Entity varied(Entity base) {
        Entity mob = base instanceof Species species ? species.withLevelVaried(rng) : base;
        if (mob.mass() != null) {
            mob = mob.withMass(vary(mob.mass()));
        }
        if (mob.speed() != null) {
            mob = mob.withSpeed(vary(mob.speed()));
        }
        Attributes attributes = mob.attributes();
        if (attributes != null) {
            mob = mob.withAttributes(attributes.vary(rng).withLevel(attributes.level()));
        }
        if (mob instanceof Creature creature) {
            mob = creature.withNaturalWeaponVaried(rng).withNaturalProtectionVaried(rng);
        }
        mob = mob.withSkills(new Skills(mob.skills()).varied(rng));
        if (mob.hpPerLevel() != null) {
            mob = mob.withHpPerLevel(vary(mob.hpPerLevel()));
        }
        return new Growth(mob).toughenedAtMaking();
    }

    private double vary(double value) {
        return draws.vary(value, Draws.VARIATION).value();
    }
}
