package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import com.pessimisticit.scarcity.world.model.rules.Breakdown;
import com.pessimisticit.scarcity.world.model.rules.Breakdown.Operation;
import com.pessimisticit.scarcity.world.model.rules.Description;
import com.pessimisticit.scarcity.world.model.rules.Description.Unit;

/** How the actions that strike a blow describe it, for a creature with attributes (docs/actions.md, "Sheet"). */
final class Offence {

    private static final String WEAPON = "weapon";

    private final Factors factors;
    private final Attributes attributes;

    Offence(Factors factors) {
        this.factors = factors;
        this.attributes = factors.entity().attributes();
    }

    /** A strike, which sets off {@code effect}. */
    Description strike(String effect) {
        WeaponStats weapon = factors.arms().weapon();
        String name = factors.arms().wielded() ? wieldedName() : null;
        Breakdown duration = Breakdown.of(WEAPON, name, weapon.strikeTime());
        if (factors.arms().wielded()) {
            duration = duration.with(Operation.MULTIPLY, "weapon-weight", factors.slowing());
        }
        duration = factors.withSkill(duration, Operation.DIVIDE, weapon.skill())
                .totalling(Strike.seconds(factors.entity()));
        return described(weapon, duration, Description.setsOff(effect).needing("target-in-reach", "no-wall-between")
                .striking(blow(name, weapon, Breakdown.of(WEAPON, name, weapon.damage()))));
    }

    /** A bash with {@code shield}, which sets off {@code effect}. */
    Description bash(Equippable shield, String effect) {
        WeaponStats weapon = Bash.blowOf(shield.mass());
        Breakdown mass = Breakdown.of(Breakdown.ONE, 1.0).with(Operation.ADD, "shield-mass",
                Breakdown.of("item-mass", shield.name(), shield.mass() / 1000.0).softened(Bash.MASS_K));
        Breakdown damage = Breakdown.of(WEAPON, Breakdown.of(Bash.NAME, Bash.BASE_DAMAGE)
                .with(Operation.MULTIPLY, "shield-weight", mass).totalling(weapon.damage()));
        Breakdown duration = factors.withSkill(Breakdown.of(WEAPON, shield.name(), weapon.strikeTime()),
                Operation.DIVIDE, weapon.skill()).totalling(Bash.seconds(factors.entity().skill(MeleeAttack.SHIELDS)));
        return described(weapon, duration, Description.setsOff(effect)
                .needing("target-in-reach", "no-wall-between", "shield-held").striking(blow(shield.name(), weapon, damage)));
    }

    /** {@code description} with the numbers every blow has. */
    private static Description described(WeaponStats weapon, Breakdown duration, Description description) {
        Din din = new Din(weapon.damageTypes());
        return description.with("duration", Unit.SECONDS, duration)
                .with("reach", Unit.METRES, Breakdown.of(WEAPON, weapon.reach()))
                .with("loudness", Unit.NONE, din.ofHit())
                .with("loudness-of-a-miss", Unit.NONE, din.ofMiss());
    }

    private Description.Blow blow(String name, WeaponStats weapon, Breakdown damage) {
        double skill = MeleeAttack.skillFactor(factors.entity().skill(weapon.skill()));
        Breakdown accuracy = factors.withSkill(Breakdown.of(WEAPON, name, weapon.accuracy())
                        .with(Operation.MULTIPLY, StatEffects.DEXTERITY, factors.dexterity()),
                Operation.MULTIPLY, weapon.skill())
                .totalling(MeleeAttack.accuracy(attributes, weapon, skill).value());
        Breakdown mean = factors.withSkill(damage.with(Operation.MULTIPLY, StatEffects.STRENGTH, factors.strength()),
                Operation.MULTIPLY, weapon.skill())
                .totalling(MeleeAttack.force(attributes, weapon, skill).mean());
        DamageRoll roll = DamageRoll.around(mean.value());
        Breakdown sd = Breakdown.of("mean", mean).with(Operation.MULTIPLY, "spread", MeleeAttack.DAMAGE_SD)
                .totalling(roll.sd());
        return new Description.Blow(name, weapon.skill(), weapon.damageTypes(), accuracy,
                new Description.DamageDraw("gaussian", mean, sd, roll.min(), roll.max()));
    }

    /** The name of the item in its main hand; null when the view doesn't hold it. */
    private String wieldedName() {
        return factors.equipped().stream().filter(item -> item.slots().contains(Slot.HAND_MAIN))
                .map(Equippable::name).findFirst().orElse(null);
    }
}
