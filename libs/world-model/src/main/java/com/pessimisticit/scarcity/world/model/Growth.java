package com.pessimisticit.scarcity.world.model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * How {@code entity} grows (docs/resources.md, "Attributes and factions", "Skills"): a character level, skill points
 * spent, and toughness, each the pure step its rule applies ({@code level-up}, {@code raise-skill}, a den's or a
 * character's making), so a caller outside the engine (the combat simulation) grows a creature exactly as the game
 * does. Deterministic: no draws.
 */
public record Growth(Entity entity) {

    public Growth {
        Check.required(entity, "entity");
    }

    /**
     * The entity one character level on ({@code level-up}; its {@code level} is experience's to set): +
     * {@link Progression#SKILL_POINTS_PER_LEVEL} skill points; a creature's {@code attributeGains} added to its
     * attributes; and, if it has hp, {@link #hpGained} added to both {@code maxHp} (absent: its hp) and {@code hp}.
     */
    public Entity levelledUp() {
        int points = (entity.skillPoints() == null ? 0 : entity.skillPoints()) + Progression.SKILL_POINTS_PER_LEVEL;
        Entity with = entity.withSkillPoints(points);
        AttributeGains gains = attributeGains();
        if (gains != null) {
            with = with.withAttributes(gains.added(entity.attributes()));
        }
        if (entity.hp() == null) {
            return with;
        }
        double base = entity.maxHp() == null ? entity.hp() : entity.maxHp();
        double more = hpGained();
        return with.withMaxHp(base + more).withHp(entity.hp() + more);
    }

    /** What a level adds to its attributes: a creature's {@code attributeGains}; null for anything else. */
    public AttributeGains attributeGains() {
        return entity instanceof Creature creature ? creature.attributeGains() : null;
    }

    /**
     * The hp a level adds: its {@code hpPerLevel} times its toughness factor, or by default
     * {@link Progression#HP_PER_LEVEL_FRACTION} of its max hp (absent: its hp), which has the factor already.
     */
    public double hpGained() {
        if (entity.hpPerLevel() != null) {
            return entity.hpPerLevel() * Progression.toughnessFactor(entity.skill(Progression.TOUGHNESS));
        }
        return Progression.HP_PER_LEVEL_FRACTION * (entity.maxHp() == null ? entity.hp() : entity.maxHp());
    }

    /** The levels one point buys in {@code skill}: a creature's aptitude ({@link Creature#aptitude}); 1.0 otherwise. */
    public double aptitude(String skill) {
        return entity instanceof Creature creature ? creature.aptitude(skill) : 1.0;
    }

    /**
     * The entity after spending {@code points} of its skill points on {@code skill} ({@code raise-skill}), which it
     * must have discovered and have the points for: the skill rises by {@code points} times {@link #aptitude};
     * toughness rescales its hp ({@link #toughened}).
     */
    public Entity raised(String skill, int points) {
        double level = entity.skill(skill) + points * aptitude(skill);
        Entity spent = entity.withSkillPoints(entity.skillPoints() - points);
        if (Progression.TOUGHNESS.equals(skill)) {
            return new Growth(spent).toughened(level);
        }
        Map<String, Double> skills = new LinkedHashMap<>(spent.skills());
        skills.put(skill, level);
        return spent.withSkills(skills);
    }

    /**
     * The entity with its toughness now {@code level} and its max hp scaled to match ({@link
     * Progression#toughnessFactor}): from {@code factor(old) × untoughened} to {@code factor(level) × untoughened}, and
     * hp up or down by the same amount, so a creature that toughens heals what it gained. One with no hp only has its
     * skill set.
     */
    public Entity toughened(double level) {
        Map<String, Double> skills = new LinkedHashMap<>(entity.skills());
        double before = entity.skill(Progression.TOUGHNESS);
        skills.put(Progression.TOUGHNESS, level);
        Entity with = entity.withSkills(skills);
        if (entity.hp() == null) {
            return with;
        }
        double maxHp = entity.maxHp() == null ? entity.hp() : entity.maxHp();
        double scaled = maxHp * Progression.toughnessFactor(level) / Progression.toughnessFactor(before);
        return with.withMaxHp(scaled).withHp(entity.hp() + scaled - maxHp);
    }

    /**
     * The newly made entity, whose hp and max hp are still its race's or species' (untoughened), with both multiplied
     * by its toughness factor; unchanged when it has no hp or no toughness.
     */
    public Entity toughenedAtMaking() {
        double factor = Progression.toughnessFactor(entity.skill(Progression.TOUGHNESS));
        if (entity.hp() == null || factor == 1.0) {
            return entity;
        }
        Entity with = entity.withHp(entity.hp() * factor);
        return entity.maxHp() == null ? with : with.withMaxHp(entity.maxHp() * factor);
    }
}
