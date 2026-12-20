package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.AttributeGains;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Progression;

/**
 * {@code level-up}: {@code entity} reached character level {@code level}, which {@code experience} triggers once for
 * each whole level a share crosses. It gains {@link Progression#SKILL_POINTS_PER_LEVEL} {@code skillPoints}, and, if it
 * is damageable, its {@code hpPerLevel} (by default {@link Progression#HP_PER_LEVEL_FRACTION} of its max hp) added to
 * both {@code maxHp} and {@code hp}; an entity with no {@code maxHp} starts from its current {@code hp}. One with
 * {@code attributeGains} (a character, from its race) adds them to its strength, dexterity and intelligence.
 * Deterministic.
 * An entity that is gone is skipped.
 */
public final class LevelUp implements Effect<LevelUp.Params> {

    public static final LevelUp INSTANCE = new LevelUp();

    public record Params(@JsonProperty(required = true) String entity, @JsonProperty(required = true) int level) {
        public Params {
            Check.text(entity, "entity");
            if (level < 2) {
                throw new IllegalArgumentException("level: must be >= 2, got " + level);
            }
        }
    }

    /**
     * What it has now; {@code maxHp}, {@code hp} and {@code hpGained} are absent for an entity with no hp, and
     * {@code attributesGained} and {@code attributes} for one with no {@code attributeGains}.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Result(String entity, int level, int skillPoints, Double maxHp, Double hp, Double hpGained,
            AttributeGains attributesGained, Attributes attributes) {
    }

    /** The result when there was no one to level. */
    public record Skipped(String skipped) {
    }

    @Override
    public String name() {
        return "level-up";
    }

    @Override
    public Class<Params> params() {
        return Params.class;
    }

    @Override
    public LogTag logTag(Params params, AreaView areaView, String source) {
        return MessageType.LEVEL_UP.involving(areaView, params.entity());
    }

    @Override
    public void run(Params params, EffectContext ctx) {
        String id = params.entity();
        if (!ctx.exists(id)) {
            ctx.result(new Skipped("gone"));
            return;
        }
        Double gained = ctx.peek(id).hp() == null ? null : hpGained(ctx.peek(id));
        ctx.update(id, LevelUp::gain);
        Entity after = ctx.peek(id);
        AttributeGains attributesGained = gains(after);
        ctx.result(new Result(id, params.level(), after.skillPoints(), after.maxHp(), after.hp(), gained,
                attributesGained, attributesGained == null ? null : after.attributes()));
    }

    private static Entity gain(Entity entity) {
        int points = (entity.skillPoints() == null ? 0 : entity.skillPoints()) + Progression.SKILL_POINTS_PER_LEVEL;
        Entity with = entity.withSkillPoints(points);
        AttributeGains gains = gains(entity);
        if (gains != null) {
            with = with.withAttributes(gains.added(entity.attributes()));
        }
        if (entity.hp() == null) {
            return with;
        }
        double base = entity.maxHp() == null ? entity.hp() : entity.maxHp();
        double more = hpGained(entity);
        return with.withMaxHp(base + more).withHp(entity.hp() + more);
    }

    /** What a level adds to {@code entity}'s attributes: a creature's {@code attributeGains}; null for anything else. */
    private static AttributeGains gains(Entity entity) {
        return entity instanceof Creature creature ? creature.attributeGains() : null;
    }

    private static double hpGained(Entity entity) {
        if (entity.hpPerLevel() != null) {
            return entity.hpPerLevel();
        }
        return Progression.HP_PER_LEVEL_FRACTION * (entity.maxHp() == null ? entity.hp() : entity.maxHp());
    }
}
