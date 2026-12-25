package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Breakdown;
import com.pessimisticit.scarcity.world.model.rules.Breakdown.Operation;
import com.pessimisticit.scarcity.world.model.rules.Hearing;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.List;

/**
 * What {@code entity}'s stats and items make of the numbers the rules use, each as the rule works it out and with what
 * it is made of. The factors that read attributes are only for an entity that has them.
 *
 * @param entity the creature, as it is now
 * @param equipped what it wears and wields, in the order it holds them
 * @param missile the first item it carries that can be thrown; null with none
 * @param time the game time now
 */
record Factors(Entity entity, List<Equippable> equipped, Item missile, Arms arms,
        MeleeAttack.Worn worn, MeleeAttack.Evasion evasion, double time) {

    static final String SKILL = "skill";
    static final String ITEM = "item";
    /** Strength and dexterity together. */
    static final String ATTRIBUTES = "attributes";
    private static final double GRAMS_PER_KILOGRAM = 1000.0;

    static Factors of(Actor self) {
        Entity entity = self.entity();
        AreaView areaView = self.areaView();
        List<Item> items = areaView.itemsIn(self.id()).stream().map(areaView::peekItem).toList();
        List<Equippable> equipped = items.stream()
                .filter(Equippable.class::isInstance).map(Equippable.class::cast)
                .filter(Equippable::equipped).toList();
        Item missile = items.stream().filter(Item::throwable).findFirst().orElse(null);
        MeleeAttack.Worn worn = MeleeAttack.worn(self.id(), areaView);
        return new Factors(entity, equipped, missile, new Arms(entity), worn,
                MeleeAttack.evasion(entity, worn, areaView.time()), areaView.time());
    }

    /** {@code breakdown} with what works on its {@code capacity} for a while applied by {@code operation}. */
    Breakdown affected(Breakdown breakdown, Operation operation, Capacity capacity) {
        return breakdown.affected(operation, entity, capacity, time);
    }

    double attackSpeed() {
        return entity.changed(Capacity.ATTACK_SPEED, 1.0, time);
    }

    private Attributes attributes() {
        return entity.attributes();
    }

    /** What strength and dexterity, as {@code weapon} splits them, multiply the damage of a blow with it by. */
    Breakdown attributes(WeaponStats weapon) {
        String label = weapon.finesse() == null ? StatEffects.STRENGTH : ATTRIBUTES;
        return Breakdown.of(Breakdown.ONE, 1.0).with(Operation.ADD, label, power(weapon).softened(MeleeAttack.STRENGTH_K))
                .totalling(MeleeAttack.attributeFactor(attributes(), weapon));
    }

    /** The same for the damage and the range of a throw of its {@link #missile}, by whose name it is called. */
    Breakdown throwing() {
        WeaponStats weapon = missile.thrown();
        return Breakdown.of(Breakdown.ONE, 1.0).with(Operation.ADD, ITEM, missile.name(), power(weapon).softened(MeleeAttack.STRENGTH_K))
                .totalling(MeleeAttack.attributeFactor(attributes(), weapon));
    }

    private Breakdown power(WeaponStats weapon) {
        Breakdown strength = Breakdown.of(StatEffects.STRENGTH, attributes().strength());
        if (weapon.finesse() == null) {
            return strength;
        }
        return strength.with(Operation.MULTIPLY, "strength-share", 1 - weapon.finesse())
                .with(Operation.ADD, StatEffects.DEXTERITY, Breakdown.of(StatEffects.DEXTERITY, attributes().dexterity())
                        .with(Operation.MULTIPLY, "finesse", weapon.finesse()))
                .totalling(weapon.power(attributes()));
    }

    /** What dexterity multiplies accuracy and evasion by. */
    Breakdown dexterity() {
        double dexterity = attributes().dexterity();
        return Breakdown.factor(StatEffects.DEXTERITY, dexterity, MeleeAttack.DEXTERITY_K)
                .totalling(MeleeAttack.dexterityFactor(dexterity));
    }

    /** What dexterity divides the loudness of its steps by. */
    Breakdown quietness() {
        return Step.quieting(attributes().dexterity());
    }

    /** What intelligence multiplies the keenness of its hearing by. */
    Breakdown intelligence() {
        double intelligence = attributes().intelligence();
        return Breakdown.factor(StatEffects.INTELLIGENCE, intelligence, Hearing.INTELLIGENCE_K)
                .totalling(Hearing.intelligenceFactor(intelligence));
    }

    /** What listening multiplies the keenness of its hearing by. */
    Breakdown listening() {
        return skillFactor(Hearing.LISTENING, Hearing.LISTENING_K)
                .totalling(Hearing.listeningFactor(entity.skill(Hearing.LISTENING)));
    }

    /** The factor of {@code skill}; 1 for one not discovered. */
    Breakdown skill(String skill) {
        return skillFactor(skill, MeleeAttack.SKILL_K).totalling(MeleeAttack.skillFactor(entity.skill(skill)));
    }

    /** What toughness multiplies max hp by. */
    Breakdown toughness() {
        return skillFactor(Progression.TOUGHNESS, Progression.TOUGHNESS_K)
                .totalling(Progression.toughnessFactor(entity.skill(Progression.TOUGHNESS)));
    }

    private Breakdown skillFactor(String skill, double k) {
        return Breakdown.of(Breakdown.ONE, 1.0).with(Operation.ADD, SKILL, skill,
                Breakdown.of(SKILL, skill, entity.skill(skill)).softened(k));
    }

    /** {@code breakdown} with the factor of {@code skill} applied, if it is discovered: the client learns of no other. */
    Breakdown withSkill(Breakdown breakdown, Operation operation, String skill) {
        return entity.skills().containsKey(skill) ? breakdown.with(operation, SKILL, skill, skill(skill)) : breakdown;
    }

    /** {@code untoughened} with what toughness makes of it, if it is discovered. */
    Breakdown withToughness(Breakdown untoughened) {
        return entity.skills().containsKey(Progression.TOUGHNESS)
                ? untoughened.with(Operation.MULTIPLY, SKILL, Progression.TOUGHNESS, toughness()) : untoughened;
    }

    /** What an attribute ({@code label}) of {@code level} adds to the factor of its regeneration. */
    private static Breakdown regenerationGain(String label, double level) {
        return Breakdown.of(label, level).softened(Progression.REGENERATION_K)
                .totalling(Attributes.regenerationGain(level));
    }

    Breakdown strengthsRegeneration() {
        return regenerationGain(StatEffects.STRENGTH, attributes().strength());
    }

    Breakdown dexteritysRegeneration() {
        return regenerationGain(StatEffects.DEXTERITY, attributes().dexterity());
    }

    /** What the mass of the wielded weapon multiplies the time of a strike by. */
    Breakdown slowing() {
        Breakdown one = Breakdown.of(Breakdown.ONE, 1.0);
        if (!arms.wielded()) {
            return one;
        }
        Breakdown load = Breakdown.of("weapon-mass", arms.kilograms())
                .with(Operation.DIVIDE, StatEffects.STRENGTH, attributes().strength());
        return one.with(Operation.ADD, "weapon-load", load.softened(Strike.MASS_K))
                .totalling(Strike.slowing(arms, entity));
    }

    /** What the mass it wears divides evasion by. */
    Breakdown encumbrance() {
        Breakdown load = Breakdown.of("nothing", 0.0);
        for (Equippable item : equipped) {
            if (MeleeAttack.burdens(item)) {
                load = load.with(Operation.ADD, "item-mass", item.name(),
                        new Breakdown(item.mass() / GRAMS_PER_KILOGRAM, List.of()));
            }
        }
        load = load.with(Operation.DIVIDE, StatEffects.STRENGTH, attributes().strength());
        load = withSkill(load, Operation.DIVIDE, MeleeAttack.ARMOUR);
        return Breakdown.of(Breakdown.ONE, 1.0).with(Operation.ADD, "load", load.softened(MeleeAttack.ENCUMBRANCE_K))
                .totalling(evasion.encumbrance());
    }

    /** What the shields it holds multiply evasion by. */
    Breakdown shield() {
        Breakdown bonus = Breakdown.of("nothing", 0.0);
        for (Equippable item : equipped) {
            if (MeleeAttack.burdens(item) && item.evasion() > 0.0) {
                bonus = bonus.with(Operation.ADD, ITEM, item.name(), new Breakdown(item.evasion(), List.of()));
            }
        }
        bonus = withSkill(bonus, Operation.MULTIPLY, MeleeAttack.SHIELDS);
        return Breakdown.of(Breakdown.ONE, 1.0).with(Operation.ADD, "shields", bonus).totalling(evasion.shield());
    }
}
