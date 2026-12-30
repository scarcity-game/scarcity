package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import com.pessimisticit.scarcity.world.model.rules.Breakdown;
import com.pessimisticit.scarcity.world.model.rules.Breakdown.Operation;
import com.pessimisticit.scarcity.world.model.rules.Description;
import com.pessimisticit.scarcity.world.model.rules.Description.Unit;

/** How the actions that strike a blow describe it (docs/actions.md, "Sheet"). */
final class Offence {

    private static final String WEAPON = "weapon";

    private final Factors factors;
    private final Attributes attributes;

    Offence(Factors factors) {
        this.factors = factors;
        this.attributes = factors.entity().attributes();
    }

    /** A strike by a creature with attributes, which sets off {@code effect}. */
    Description strike(String effect) {
        WeaponStats weapon = factors.arms().weapon();
        String name = factors.arms().wielded() ? wieldedName() : null;
        Breakdown duration = Breakdown.of(WEAPON, name, weapon.strikeTime());
        if (factors.arms().wielded()) {
            duration = duration.with(Operation.MULTIPLY, "weapon-weight", factors.slowing());
        }
        duration = factors.withSkill(duration, Operation.DIVIDE, weapon.skill())
                .totalling(factors.arms().seconds());
        return described(weapon, duration, Description.setsOff(effect).needing("target-in-reach", "no-wall-between")
                .striking(blow(name, weapon, Breakdown.of(WEAPON, name, weapon.damage()), factors.attributes(weapon))));
    }

    /** A bash by a creature with attributes with {@code shield}, which sets off {@code effect}. */
    Description bash(Equippable shield, String effect) {
        WeaponStats weapon = Bash.blowOf(shield.mass());
        Breakdown mass = Breakdown.of(Breakdown.ONE, 1.0).with(Operation.ADD, "shield-mass",
                Breakdown.of("item-mass", shield.name(), shield.mass() / 1000.0).softened(Bash.MASS_K));
        Breakdown damage = Breakdown.of(WEAPON, Breakdown.of(Bash.NAME, Bash.BASE_DAMAGE)
                .with(Operation.MULTIPLY, "shield-weight", mass).totalling(weapon.damage()));
        Breakdown duration = factors.withSkill(Breakdown.of(WEAPON, shield.name(), weapon.strikeTime()),
                Operation.DIVIDE, weapon.skill()).totalling(Bash.seconds(factors.entity().skill(MeleeAttack.SHIELDS)));
        return described(weapon, duration, Description.setsOff(effect)
                .needing("target-in-reach", "no-wall-between", "shield-held")
                .striking(blow(shield.name(), weapon, damage, factors.attributes(weapon))));
    }

    /** A throw, which sets off {@code effect}: of the first item it carries that can be thrown. */
    Description thrown(String effect) {
        Breakdown duration = factors
                .withSkill(Breakdown.of("always", Throw.THROW_TIME), Operation.DIVIDE, LineAttack.THROWING)
                .totalling(Throw.seconds(factors.entity().skill(LineAttack.THROWING)));
        Description description = Description.setsOff(effect)
                .needing("throwable-item", "target-in-reach", "no-wall-between")
                .with("duration", Unit.SECONDS, duration);
        if (factors.missile() == null) {
            return description;
        }
        Missile missile = new Missile(factors.entity(), factors.missile().single());
        String name = missile.item().name();
        WeaponStats weapon = missile.weapon();
        Breakdown attributed = attributes == null ? null : factors.throwing();
        Breakdown weight = Breakdown.of("item-mass", name, missile.kilograms()).with(Operation.POWER, "exponent", 0.5);
        Breakdown damage = Breakdown.of("one-kilogram", LineAttack.THROWN_DAMAGE)
                .with(Operation.MULTIPLY, "item-weight", weight).totalling(weapon.damage());
        Breakdown range = Breakdown.of("always", Throw.RANGE);
        if (attributed != null) {
            range = range.with(Operation.MULTIPLY, Factors.ATTRIBUTES, attributed);
        }
        return description.with("reach", Unit.METRES, range.totalling(missile.range()))
                .with("loudness", Unit.NONE, new Din(weapon.damageTypes()).ofHit()
                        .with(Operation.MULTIPLY, "item-weight", weight).totalling(missile.loudness()))
                .striking(blow(name, weapon, damage, attributed));
    }

    /** {@code description} with the numbers every blow has. */
    private static Description described(WeaponStats weapon, Breakdown duration, Description description) {
        Din din = new Din(weapon.damageTypes());
        return description.with("duration", Unit.SECONDS, duration)
                .with("reach", Unit.METRES, Breakdown.of(WEAPON, weapon.reach()))
                .with("loudness", Unit.NONE, din.ofHit())
                .with("loudness-of-a-miss", Unit.NONE, din.ofMiss());
    }

    /** A blow with {@code weapon}; {@code attributed} is what attributes multiply its damage by, null without any. */
    private Description.Blow blow(String name, WeaponStats weapon, Breakdown damage, Breakdown attributed) {
        double skill = MeleeAttack.skillFactor(factors.entity().skill(weapon.skill()));
        Handling handling = new Handling(attributes, weapon);
        Breakdown aim = Breakdown.of(WEAPON, name, weapon.accuracy());
        Breakdown force = damage;
        if (attributed != null) {
            aim = aim.with(Operation.MULTIPLY, StatEffects.DEXTERITY, factors.dexterity());
            String label = weapon.finesse() == null ? StatEffects.STRENGTH : Factors.ATTRIBUTES;
            force = force.with(Operation.MULTIPLY, label, attributed);
        }
        double effects = factors.own().changed(Capacity.ACCURACY, 1.0, factors.time());
        Breakdown accuracy = factors.affected(factors.withSkill(aim, Operation.MULTIPLY, weapon.skill()),
                Operation.MULTIPLY, Capacity.ACCURACY).totalling(handling.accuracy(skill, effects).value());
        DamageRoll roll = DamageRoll.of(handling.force(skill), 1.0);
        Breakdown mean = factors.withSkill(force, Operation.MULTIPLY, weapon.skill()).totalling(roll.mode())
                .with(Operation.ADD, "damage-above", Draw.SplitGaussian.HALF_MEAN * roll.right())
                .with(Operation.SUBTRACT, "damage-below", Draw.SplitGaussian.HALF_MEAN * roll.left())
                .totalling(roll.mean());
        return new Description.Blow(name, weapon.skill(), weapon.damageTypes(), accuracy,
                StrikeOdds.Hit.Crushing.of(Math.log(accuracy.value())).chance(),
                Procs.STANDARD.odds(factors.entity(), weapon),
                new Description.DamageDraw("split-gaussian", roll.mode(), roll.left(), roll.right(), mean, roll.min(),
                        roll.max()));
    }

    /** The name of the item in its main hand; null when the view doesn't hold it. */
    private String wieldedName() {
        return factors.equipped().stream().filter(item -> item.slots().contains(Slot.HAND_MAIN))
                .map(Equippable::name).findFirst().orElse(null);
    }
}
