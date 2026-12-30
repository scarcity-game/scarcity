package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.Toughness;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.Working;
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
 * @param own the creature
 * @param entity it with the attributes it has now ({@link Entity#affected})
 * @param equipped what it wears and wields, in the order it holds them
 * @param missile the first item it carries that can be thrown; null with none
 * @param time the game time now
 */
record Factors(Entity own, Entity entity, List<Equippable> equipped, Item missile, Arms arms,
        MeleeAttack.Worn worn, MeleeAttack.Evasion evasion, double time) {

    static final String SKILL = "skill";
    static final String ITEM = "item";
    /** Strength and dexterity together. */
    static final String ATTRIBUTES = "attributes";
    private static final double GRAMS_PER_KILOGRAM = 1000.0;

    static Factors of(Actor self) {
        AreaView areaView = self.areaView();
        Entity entity = self.entity().affected(areaView.time());
        List<Item> items = areaView.itemsIn(self.id()).stream().map(areaView::peekItem).toList();
        List<Equippable> equipped = items.stream()
                .filter(Equippable.class::isInstance).map(Equippable.class::cast)
                .filter(Equippable::equipped).toList();
        Item missile = items.stream().filter(Item::throwable).findFirst().orElse(null);
        MeleeAttack.Worn worn = MeleeAttack.Worn.of(self.id(), areaView);
        return new Factors(self.entity(), entity, equipped, missile, new Arms(entity), worn,
                worn.evasion(entity, areaView.time()), areaView.time());
    }

    /** {@code breakdown} with what works on its {@code capacity} for a while applied by {@code operation}. */
    Breakdown affected(Breakdown breakdown, Operation operation, Capacity capacity) {
        return breakdown.affected(operation, own, capacity, time);
    }

    /** Its strength, what works on that, and its might. */
    private Breakdown strength() {
        return mighty(affected(Breakdown.of(StatEffects.STRENGTH, own.attributes().strength()), Operation.MULTIPLY,
                Capacity.STRENGTH)).totalling(attributes().strength());
    }

    /** Its dexterity, likewise. */
    private Breakdown dexterityNow() {
        return mighty(affected(Breakdown.of(StatEffects.DEXTERITY, own.attributes().dexterity()), Operation.MULTIPLY,
                Capacity.DEXTERITY)).totalling(attributes().dexterity());
    }

    /** Its intelligence, likewise. */
    private Breakdown intelligenceNow() {
        return mighty(affected(Breakdown.of(StatEffects.INTELLIGENCE, own.attributes().intelligence()),
                Operation.MULTIPLY, Capacity.INTELLIGENCE)).totalling(attributes().intelligence());
    }

    /** The level of {@code skill}, what it wears adds to it, and its might. */
    private Breakdown level(String skill) {
        Breakdown level = Breakdown.of(SKILL, skill, own.skill(skill));
        for (Working each : own.working(time)) {
            if (each.skills().containsKey(skill)) {
                level = level.with(Operation.ADD, each.source(), each.name(),
                        new Breakdown(each.skills().get(skill), List.of()));
            }
        }
        return mighty(level).totalling(entity.skill(skill));
    }

    private Breakdown mighty(Breakdown breakdown) {
        return own instanceof Creature creature && creature.might() != null
                ? breakdown.with(Operation.MULTIPLY, "might", creature.might()) : breakdown;
    }

    /** {@code 1 + soft(stat, k)}. */
    private static Breakdown factor(String label, Breakdown stat, double k) {
        return Breakdown.of(Breakdown.ONE, 1.0).with(Operation.ADD, label, stat.softened(k));
    }

    private Attributes attributes() {
        return entity.attributes();
    }

    /** What strength and dexterity, as {@code weapon} splits them, multiply the damage of a blow with it by. */
    Breakdown attributes(WeaponStats weapon) {
        String label = weapon.finesse() == null ? StatEffects.STRENGTH : ATTRIBUTES;
        return Breakdown.of(Breakdown.ONE, 1.0)
                .with(Operation.ADD, label, power(weapon).softened(MeleeAttack.STRENGTH_K))
                .totalling(new Handling(attributes(), weapon).attributeFactor());
    }

    /** The same for the damage and the range of a throw of its {@link #missile}, by whose name it is called. */
    Breakdown throwing() {
        WeaponStats weapon = missile.thrown();
        return Breakdown.of(Breakdown.ONE, 1.0)
                .with(Operation.ADD, ITEM, missile.name(), power(weapon).softened(MeleeAttack.STRENGTH_K))
                .totalling(new Handling(attributes(), weapon).attributeFactor());
    }

    private Breakdown power(WeaponStats weapon) {
        Breakdown strength = strength();
        if (weapon.finesse() == null) {
            return strength;
        }
        return strength.with(Operation.MULTIPLY, "strength-share", 1 - weapon.finesse())
                .with(Operation.ADD, StatEffects.DEXTERITY,
                        dexterityNow()
                                .with(Operation.MULTIPLY, "finesse", weapon.finesse()))
                .totalling(weapon.power(attributes()));
    }

    /** What strength, as {@code weapon} takes it, divides the spread of a blow's damage below its mode by. */
    Breakdown shortening(WeaponStats weapon) {
        Breakdown strength = weapon.finesse() == null ? strength()
                : strength().with(Operation.MULTIPLY, "strength-share", 1 - weapon.finesse());
        return factor(StatEffects.STRENGTH, strength, MeleeAttack.TAIL_K)
                .totalling(new Handling(attributes(), weapon).shortening());
    }

    /** What dexterity, likewise, multiplies the spread above it by; null for a weapon that takes none. */
    Breakdown lengthening(WeaponStats weapon) {
        return weapon.finesse() == null ? null
                : factor(StatEffects.DEXTERITY, dexterityNow().with(Operation.MULTIPLY, "finesse", weapon.finesse()),
                        MeleeAttack.TAIL_K).totalling(new Handling(attributes(), weapon).lengthening());
    }

    /** What dexterity multiplies accuracy and evasion by. */
    Breakdown dexterity() {
        double dexterity = attributes().dexterity();
        return factor(StatEffects.DEXTERITY, dexterityNow(), MeleeAttack.DEXTERITY_K)
                .totalling(MeleeAttack.dexterityFactor(dexterity));
    }

    /** What dexterity divides the loudness of its steps by. */
    Breakdown quietness() {
        return Step.quieting(attributes().dexterity());
    }

    /** What intelligence multiplies the keenness of its hearing by. */
    Breakdown intelligence() {
        double intelligence = attributes().intelligence();
        return factor(StatEffects.INTELLIGENCE, intelligenceNow(), Hearing.INTELLIGENCE_K)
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
                .totalling(new Toughness(entity.skill(Progression.TOUGHNESS)).factor());
    }

    private Breakdown skillFactor(String skill, double k) {
        return Breakdown.of(Breakdown.ONE, 1.0).with(Operation.ADD, SKILL, skill,
                level(skill).softened(k));
    }

    /**
     * {@code breakdown} with the factor of {@code skill} applied, if it is discovered: the client learns of no other.
     */
    Breakdown withSkill(Breakdown breakdown, Operation operation, String skill) {
        return entity.skills().containsKey(skill) ? breakdown.with(operation, SKILL, skill, skill(skill)) : breakdown;
    }

    /** {@code untoughened} with what toughness makes of it, if it is discovered. */
    Breakdown withToughness(Breakdown untoughened) {
        return entity.skills().containsKey(Progression.TOUGHNESS)
                ? untoughened.with(Operation.MULTIPLY, SKILL, Progression.TOUGHNESS, toughness()) : untoughened;
    }

    /** What an attribute of {@code level} adds to the factor of its max hp, or of its regeneration. */
    private static Breakdown healthGain(Breakdown level) {
        return level.softened(Progression.HEALTH_K).totalling(Attributes.healthGain(level.value()));
    }

    /** By its own strength, not what works on it for a while: max hp doesn't follow that. */
    Breakdown strengthsMaxHp() {
        return healthGain(Breakdown.of(StatEffects.STRENGTH, own.attributes().strength()));
    }

    /** By its own dexterity, likewise. */
    Breakdown dexteritysMaxHp() {
        return healthGain(Breakdown.of(StatEffects.DEXTERITY, own.attributes().dexterity()));
    }

    Breakdown strengthsRegeneration() {
        return healthGain(strength());
    }

    Breakdown dexteritysRegeneration() {
        return healthGain(dexterityNow());
    }

    /** What its own attributes multiply its max hp by. */
    Breakdown maxHpFactor() {
        return healthFactor(strengthsMaxHp(), dexteritysMaxHp(), own.attributes());
    }

    /** What the attributes it has now multiply its regeneration by. */
    Breakdown regenerationFactor() {
        return healthFactor(strengthsRegeneration(), dexteritysRegeneration(), attributes());
    }

    private static Breakdown healthFactor(Breakdown strength, Breakdown dexterity, Attributes of) {
        return Breakdown.of(Breakdown.ONE, 1.0).with(Operation.ADD, StatEffects.STRENGTH, strength)
                .with(Operation.ADD, StatEffects.DEXTERITY, dexterity).totalling(of.healthFactor());
    }

    /** What the mass of the wielded weapon multiplies the time of a strike by. */
    Breakdown slowing() {
        Breakdown one = Breakdown.of(Breakdown.ONE, 1.0);
        if (!arms.wielded()) {
            return one;
        }
        Breakdown load = Breakdown.of("weapon-mass", arms.kilograms())
                .with(Operation.DIVIDE, StatEffects.STRENGTH, strength());
        return one.with(Operation.ADD, "weapon-load", load.softened(Strike.MASS_K))
                .totalling(arms.slowing());
    }

    /** What the mass it wears divides evasion by. */
    Breakdown encumbrance() {
        Breakdown load = Breakdown.of("nothing", 0.0);
        for (Equippable item : worn.items()) {
            load = load.with(Operation.ADD, "item-mass", item.name(),
                    new Breakdown(item.mass() / GRAMS_PER_KILOGRAM, List.of()));
        }
        load = load.with(Operation.DIVIDE, StatEffects.STRENGTH, strength());
        load = withSkill(load, Operation.DIVIDE, MeleeAttack.ARMOUR);
        return Breakdown.of(Breakdown.ONE, 1.0).with(Operation.ADD, "load", load.softened(MeleeAttack.ENCUMBRANCE_K))
                .totalling(evasion.encumbrance());
    }

    /** What the shields it holds multiply evasion by. */
    Breakdown shield() {
        Breakdown bonus = Breakdown.of("nothing", 0.0);
        for (Equippable item : worn.items()) {
            if (item.evasion() > 0.0) {
                bonus = bonus.with(Operation.ADD, ITEM, item.name(), new Breakdown(item.evasion(), List.of()));
            }
        }
        bonus = withSkill(bonus, Operation.MULTIPLY, MeleeAttack.SHIELDS);
        return Breakdown.of(Breakdown.ONE, 1.0).with(Operation.ADD, "shields", bonus).totalling(evasion.shield());
    }
}
