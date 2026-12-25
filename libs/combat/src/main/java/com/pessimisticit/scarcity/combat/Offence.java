package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.pessimisticit.scarcity.combat.Breakdown.Operation;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import com.pessimisticit.scarcity.world.model.item.Shield;
import java.util.ArrayList;
import java.util.List;

/** The blows a creature strikes with what it has in hand (docs/actions.md, "Sheet"). */
final class Offence {

    private static final String WEAPON = "weapon";

    /**
     * One weapon in use.
     *
     * @param action the action that strikes with it: {@code strike} or {@code bash}
     * @param weapon the item's name; absent for a natural weapon
     * @param reach metres, edge to edge
     * @param accuracy what the {@code hit} draw weighs against the target's evasion
     * @param duration seconds
     */
    public record Attack(String action, @JsonInclude(JsonInclude.Include.NON_NULL) String weapon, String skill,
            DamageTypes damageTypes, double reach, Breakdown accuracy, DamageDraw damageDraw, Breakdown duration) {
    }

    /** The {@code damage} draw of a hit, before armour: a gaussian truncated to [{@code min}, {@code max}). */
    public record DamageDraw(String dist, Breakdown mean, Breakdown sd, double min, double max) {

        private static DamageDraw around(Breakdown mean) {
            DamageRoll roll = DamageRoll.around(mean.value());
            Breakdown sd = Breakdown.of("mean", mean).with(Operation.MULTIPLY, "spread", MeleeAttack.DAMAGE_SD);
            return new DamageDraw("gaussian", mean, sd.totalling(roll.sd()), roll.min(), roll.max());
        }
    }

    private final Factors factors;
    private final Attributes attributes;

    Offence(Factors factors) {
        this.factors = factors;
        this.attributes = factors.entity().attributes();
    }

    /** Its main weapon's strike, then a bash with its shield if it holds one; none without attributes to strike with. */
    List<Attack> attacks() {
        if (attributes == null) {
            return List.of();
        }
        List<Attack> attacks = new ArrayList<>(List.of(strike()));
        factors.equipped().stream().filter(Shield.class::isInstance).findFirst()
                .ifPresent(shield -> attacks.add(bash(shield)));
        return List.copyOf(attacks);
    }

    private Attack strike() {
        WeaponStats weapon = factors.arms().weapon();
        String name = factors.arms().wielded() ? wieldedName() : null;
        Breakdown duration = Breakdown.of(WEAPON, name, weapon.strikeTime());
        if (factors.arms().wielded()) {
            duration = duration.with(Operation.MULTIPLY, "weapon-weight", factors.slowing());
        }
        duration = factors.withSkill(duration, Operation.DIVIDE, weapon.skill())
                .totalling(Strike.seconds(factors.entity()));
        return attack(Strike.NAME, name, weapon, Breakdown.of(WEAPON, name, weapon.damage()), duration);
    }

    private Attack bash(Equippable shield) {
        WeaponStats weapon = Bash.blowOf(shield.mass());
        Breakdown mass = Breakdown.of(Factors.ONE, 1.0).with(Operation.ADD, "shield-mass",
                Breakdown.of("item-mass", shield.name(), shield.mass() / 1000.0)
                        .with(Operation.SOFT, "diminishing", Bash.MASS_K));
        Breakdown damage = Breakdown.of(WEAPON, Breakdown.of(Bash.NAME, Bash.BASE_DAMAGE)
                .with(Operation.MULTIPLY, "shield-weight", mass).totalling(weapon.damage()));
        Breakdown duration = factors.withSkill(Breakdown.of(WEAPON, shield.name(), weapon.strikeTime()),
                Operation.DIVIDE, weapon.skill()).totalling(Bash.seconds(factors.entity().skill(MeleeAttack.SHIELDS)));
        return attack(Bash.NAME, shield.name(), weapon, damage, duration);
    }

    private Attack attack(String action, String name, WeaponStats weapon, Breakdown damage, Breakdown duration) {
        double skill = MeleeAttack.skillFactor(factors.entity().skill(weapon.skill()));
        Breakdown accuracy = factors.withSkill(Breakdown.of(WEAPON, name, weapon.accuracy())
                        .with(Operation.MULTIPLY, StatEffects.DEXTERITY, factors.dexterity()),
                Operation.MULTIPLY, weapon.skill())
                .totalling(MeleeAttack.accuracy(attributes, weapon, skill).value());
        String label = weapon.finesse() == null ? StatEffects.STRENGTH : Factors.ATTRIBUTES;
        Breakdown mean = factors.withSkill(damage.with(Operation.MULTIPLY, label, factors.attributes(weapon)),
                Operation.MULTIPLY, weapon.skill())
                .totalling(MeleeAttack.force(attributes, weapon, skill).mean());
        return new Attack(action, name, weapon.skill(), weapon.damageTypes(), weapon.reach(), accuracy,
                DamageDraw.around(mean), duration);
    }

    /** The name of the item in its main hand; null when the view doesn't hold it. */
    private String wieldedName() {
        return factors.equipped().stream().filter(item -> item.slots().contains(Slot.HAND_MAIN))
                .map(Equippable::name).findFirst().orElse(null);
    }
}
