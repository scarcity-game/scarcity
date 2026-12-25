package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.Wielding;

/**
 * What an entity strikes with (docs/items.md, "Weapons"): the weapon it wields, else its natural weapon, else
 * {@link #FIST}. The one place that choice is made.
 */
final class Arms {

    /** The weapon of an entity with neither a wielded weapon nor a natural one: a bare fist. */
    static final WeaponStats FIST = new WeaponStats("unarmed", 1.0, DamageTypes.BLUDGEONING, 1.0, 0.3, 1.0, 0.0);

    private static final double GRAMS_PER_KILOGRAM = 1000.0;

    private final Wielding wielding;
    private final WeaponStats natural;

    Arms(Entity entity) {
        Creature creature = entity instanceof Creature found ? found : null;
        this.wielding = creature == null ? null : creature.wielding();
        this.natural = creature == null ? null : creature.naturalWeapon();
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
