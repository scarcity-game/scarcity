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
     * attributes ({@link #withAttributes}); and, if it has hp, the hp of the level ({@link #withLevelsHp}).
     */
    public Entity levelledUp() {
        int points = (entity.skillPoints() == null ? 0 : entity.skillPoints()) + Progression.SKILL_POINTS_PER_LEVEL;
        Entity with = entity.withSkillPoints(points);
        AttributeGains gains = attributeGains();
        if (gains != null) {
            with = new Growth(with).withAttributes(gains.added(entity.attributes()));
        }
        return with.hp() == null ? with : new Growth(with).withLevelsHp();
    }

    /**
     * The entity with {@code attributes} for good, and, if it has hp, its max hp as they then make it
     * ({@link Attributes#healthFactor}), {@code hp} keeping its share ({@link #withMaxHp}). Every rule that changes a
     * creature's own strength or dexterity uses this; {@link Entity#withAttributes} sets the keys alone.
     */
    public Entity withAttributes(Attributes attributes) {
        Entity with = entity.withAttributes(attributes);
        double factor = attributes.healthFactor() / entity.attributes().healthFactor();
        return entity.hp() == null || factor == 1.0 ? with : new Growth(with).withMaxHp(factor * mostHp());
    }

    /** Its max hp; absent, its hp counts as being it. */
    private double mostHp() {
        return entity.maxHp() == null ? entity.hp() : entity.maxHp();
    }

    /**
     * The entity, which has hp, with its max hp changed (docs/creatures.md, "Max hp"): raised, hp rises with it to stay
     * the same share of it; lowered, hp only falls to the new max if it was above it. Every rule that changes max hp in
     * play uses this; {@link Entity#withMaxHp} sets the key alone. No max hp counts as hp being it.
     */
    public Entity withMaxHp(double maxHp) {
        double hp = entity.hp();
        double before = mostHp();
        double scaled = maxHp > before ? hp * maxHp / before : hp;
        return entity.withMaxHp(maxHp).withHp(Math.min(scaled, maxHp));
    }

    /** What a level adds to its attributes: a creature's {@code attributeGains}; null for anything else. */
    public AttributeGains attributeGains() {
        return entity instanceof Creature creature ? creature.attributeGains() : null;
    }

    /**
     * The entity with the max hp of one more level: its {@code hpPerLevel} times what its attributes and its toughness
     * make of it, or by default {@link Progression#HP_PER_LEVEL_FRACTION} of its max hp, which has both already.
     */
    private Entity withLevelsHp() {
        double gained = entity.hpPerLevel() == null ? Progression.HP_PER_LEVEL_FRACTION * mostHp()
                : entity.hpPerLevel() * healthFactor() * toughness(entity.skill(Progression.TOUGHNESS));
        return withMaxHp(mostHp() + gained);
    }

    private double healthFactor() {
        return entity.attributes() == null ? 1.0 : entity.attributes().healthFactor();
    }

    /** The levels one point buys in {@code skill}: a creature's aptitude ({@link Creature#aptitude}); 1.0 otherwise. */
    public double aptitude(String skill) {
        return entity instanceof Creature creature ? creature.aptitude(skill) : 1.0;
    }

    /** The level of {@code skill} once {@code points} are spent on it, whether or not it has them. */
    public double trained(String skill, int points) {
        return entity.skill(skill) + points * aptitude(skill);
    }

    /**
     * The entity after spending {@code points} of its skill points on {@code skill} ({@code raise-skill}), which it
     * must have discovered and have the points for: the skill rises to {@link #trained}; toughness
     * rescales its hp ({@link #toughened}).
     */
    public Entity raised(String skill, int points) {
        double level = trained(skill, points);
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
        return new Growth(with).withMaxHp(mostHp() * toughness(level) / toughness(before));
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
     * The newly made entity, whose hp and max hp are still untoughened, with both multiplied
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
