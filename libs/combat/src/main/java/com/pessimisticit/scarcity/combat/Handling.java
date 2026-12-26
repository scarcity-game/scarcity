package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Soft;
import com.pessimisticit.scarcity.world.model.WeaponStats;

/**
 * A weapon in the hands of one with {@code attributes}, null for one without any: what the two make of a blow or a
 * throw with it.
 */
record Handling(Attributes attributes, WeaponStats weaponStats) {

    /**
     * How much the attributes multiply a blow's or a throw's damage, and a throw's range:
     * {@code 1 + soft(power, STRENGTH_K)}, {@code power} being strength and dexterity as the weapon splits them
     * ({@link WeaponStats#power}); 1 with no attributes.
     */
    double attributeFactor() {
        return attributes == null ? 1.0 : 1 + new Soft(MeleeAttack.STRENGTH_K).of(weaponStats.power(attributes));
    }

    /** How well a blow is aimed by one with the skill factor {@code skill}, times what works on it ({@code effects}). */
    MeleeAttack.Accuracy accuracy(double skill, double effects) {
        double dexterity = attributes == null ? 1.0 : MeleeAttack.dexterityFactor(attributes.dexterity());
        return new MeleeAttack.Accuracy(weaponStats.accuracy(), dexterity, skill, effects,
                weaponStats.accuracy() * dexterity * skill * effects);
    }

    /** How hard a hit by one with the skill factor {@code skill} lands. */
    MeleeAttack.Force force(double skill) {
        double factor = attributeFactor();
        return new MeleeAttack.Force(weaponStats.damage(), factor, skill, weaponStats.damage() * factor * skill);
    }
}
