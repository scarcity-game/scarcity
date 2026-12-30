package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Soft;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.Wielding;

/**
 * What an entity strikes with (docs/items.md, "Weapons"): the weapon it wields, else its natural weapon, else
 * {@link #FIST}. The one place that choice is made.
 */
public final class Arms {

    /** The weapon of an entity with neither a wielded weapon nor a natural one: a bare fist. */
    static final WeaponStats FIST = new WeaponStats("unarmed", 1.0, DamageTypes.BLUDGEONING, 1.0, 0.3, 1.0, 0.0, null);

    private static final double GRAMS_PER_KILOGRAM = 1000.0;

    private final Entity entity;
    private final Wielding wielding;
    private final WeaponStats natural;

    public Arms(Entity entity) {
        this.entity = entity;
        Creature creature = entity instanceof Creature found ? found : null;
        this.wielding = creature == null ? null : creature.wielding();
        this.natural = creature == null ? null : creature.naturalWeapon();
    }

    /** How far it reaches, edge to edge: its blow weapon's {@code reach}. */
    public double reach() {
        return weapon().reach();
    }

    /** The seconds its strike takes, whatever its target ({@link Strike}). */
    double seconds() {
        return weapon().strikeTime() * slowing() / MeleeAttack.skillFactor(entity.skill(weapon().skill()));
    }

    /** How much longer the mass of what it wields makes its strike; 1 for a natural weapon. */
    double slowing() {
        return wielded() ? 1 + new Soft(Strike.MASS_K).of(kilograms() / entity.attributes().strength()) : 1.0;
    }

    /** The weapon the blow is struck with. */
    WeaponStats weapon() {
        if (wielding != null) {
            return wielding.weapon();
        }
        return natural != null ? natural : FIST;
    }

    /** Whether the weapon is a held item, whose mass slows the blow; a natural weapon is part of the body. */
    boolean wielded() {
        return wielding != null;
    }

    /** The wielded weapon's mass in kilograms; 0 when none is wielded. */
    double kilograms() {
        return wielding == null ? 0.0 : wielding.mass() / GRAMS_PER_KILOGRAM;
    }
}
