package com.pessimisticit.scarcity.world.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * How {@code entity} grows (docs/creatures.md, "Attributes and factions", "Skills"): a character level, skill points
 * spent, and toughness, each the pure step its rule applies ({@code level-up}, {@code raise-skill}, a den's or a
 * character's making), so a caller outside the engine (the combat simulation) grows a creature exactly as the game
 * does. Deterministic: no draws.
 */
public record Growth(Entity entity) {

    public Growth {
        Check.of("entity").required(entity);
    }

    /**
     * The entity one character level on ({@code level-up}; its {@code level} is experience's to set): +
     * {@link Progression#SKILL_POINTS_PER_LEVEL} skill points; a creature's {@code attributeGains} added to its
     * attributes; and, if it has hp, {@link #maxHpGained} added to its {@code maxHp} (absent: its hp), {@code hp}
     * keeping its share of it ({@link #withMaxHp}).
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
        return new Growth(with).withMaxHp(base + maxHpGained());
    }

    /**
     * The entity, which has hp, with its max hp changed (docs/creatures.md, "Max hp"): raised, hp rises with it to stay
     * the same share of it; lowered, hp only falls to the new max if it was above it. Every rule that changes max hp in
     * play uses this; {@link Entity#withMaxHp} sets the key alone. No max hp counts as hp being it.
     */
    public Entity withMaxHp(double maxHp) {
        double hp = entity.hp();
        double before = entity.maxHp() == null ? hp : entity.maxHp();
        double scaled = maxHp > before ? hp * maxHp / before : hp;
        return entity.withMaxHp(maxHp).withHp(Math.min(scaled, maxHp));
    }

    /** What a level adds to its attributes: a creature's {@code attributeGains}; null for anything else. */
    public AttributeGains attributeGains() {
        return entity instanceof Creature creature ? creature.attributeGains() : null;
    }

    /**
     * The max hp a level adds: its {@code hpPerLevel} times its toughness factor, or by default
     * {@link Progression#HP_PER_LEVEL_FRACTION} of its max hp (absent: its hp), which has the factor already.
     */
    public double maxHpGained() {
        if (entity.hpPerLevel() != null) {
            return entity.hpPerLevel() * toughness(entity.skill(Progression.TOUGHNESS));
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
     * Toughness#factor}): from {@code factor(old) × untoughened} to {@code factor(level) × untoughened}, and
     * hp keeping its share of it ({@link #withMaxHp}). One with no hp only has its skill set.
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
        return new Growth(with).withMaxHp(maxHp * toughness(level) / toughness(before));
    }

    /** Its toughness factor with that skill at {@code level}, and what it wears adding its own. */
    private double toughness(double level) {
        return new Toughness(level + entity.skillAdded(Progression.TOUGHNESS)).factor();
    }

    /**
     * The entity, a creature, with {@code worn} at work on it in place of what was: with its hp brought up to date
     * first, as what it comes back by may change, and max hp as its toughness then makes it. Hp keeps its share of
     * that either way ({@link #withMaxHp} would let it be healed by taking a thing off and putting it on).
     */
    Creature enchanted(List<WornEnchantment> worn, double time) {
        Creature now = (Creature) entity.asOf(time);
        Creature after = now.withEnchantments(worn);
        double level = now.skill(Progression.TOUGHNESS);
        double factor = new Growth(after).toughness(level) / new Growth(now).toughness(level);
        if (factor == 1.0 || now.hp() == null) {
            return after;
        }
        Entity scaled = now.maxHp() == null ? after : after.withMaxHp(factor * now.maxHp());
        return (Creature) scaled.withHp(factor * now.hp());
    }

    /**
     * The newly made entity, whose hp and max hp are still its race's or species' (untoughened), with both multiplied
     * by its toughness factor; unchanged when it has no hp or no toughness.
     */
    public Entity toughenedAtMaking() {
        double factor = toughness(entity.skill(Progression.TOUGHNESS));
        if (entity.hp() == null || factor == 1.0) {
            return entity;
        }
        Entity with = entity.withHp(entity.hp() * factor);
        return entity.maxHp() == null ? with : with.withMaxHp(entity.maxHp() * factor);
    }
}
