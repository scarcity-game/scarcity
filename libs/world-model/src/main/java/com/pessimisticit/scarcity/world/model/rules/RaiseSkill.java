package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * {@code raise-skill}: {@code entity} spends {@code points} of its unspent {@code skillPoints} on the skill
 * {@code skill}, which it has discovered: the skill's level rises by {@code points} times its aptitude for the skill
 * ({@link Creature#aptitude}; 1.0 unless it is a creature with one) and the skill points fall by {@code points}
 * (docs/resources.md, "Skills"). The only way a skill rises. {@code train} triggers it. Deterministic. Skipped,
 * changing nothing, when the entity is gone, has not discovered the skill, or has fewer than {@code points} unspent.
 */
public final class RaiseSkill implements Effect<RaiseSkill.Params> {

    public static final RaiseSkill INSTANCE = new RaiseSkill();

    public record Params(
            @JsonProperty(required = true) String entity,
            @JsonProperty(required = true) String skill,
            @JsonProperty(required = true) int points) {
        public Params {
            Check.text(entity, "entity");
            Check.text(skill, "skill");
            if (points < 1) {
                throw new IllegalArgumentException("points: must be >= 1, got " + points);
            }
        }
    }

    /** What it has now: the aptitude the points were spent at, the skill's level and the skill points left. */
    public record Result(String entity, String skill, int points, double aptitude, double level, int skillPoints) {
    }

    /** The result when nothing was spent: {@code gone}, {@code not discovered} or {@code not enough skill points}. */
    public record Skipped(String skipped) {
    }

    @Override
    public String name() {
        return "raise-skill";
    }

    @Override
    public Class<Params> params() {
        return Params.class;
    }

    @Override
    public LogTag logTag(Params params, AreaView areaView, String source) {
        return MessageType.SKILL.involving(areaView, params.entity());
    }

    @Override
    public void run(Params params, EffectContext ctx) {
        String id = params.entity();
        if (!ctx.exists(id)) {
            ctx.result(new Skipped("gone"));
            return;
        }
        Entity entity = ctx.peek(id);
        if (!entity.skills().containsKey(params.skill())) {
            ctx.result(new Skipped("not discovered"));
            return;
        }
        int unspent = entity.skillPoints() == null ? 0 : entity.skillPoints();
        if (unspent < params.points()) {
            ctx.result(new Skipped("not enough skill points"));
            return;
        }
        double aptitude = entity instanceof Creature creature ? creature.aptitude(params.skill()) : 1.0;
        ctx.update(id, current -> {
            Map<String, Double> skills = new LinkedHashMap<>(current.skills());
            skills.merge(params.skill(), params.points() * aptitude, Double::sum);
            return current.withSkills(skills).withSkillPoints(unspent - params.points());
        });
        ctx.result(new Result(id, params.skill(), params.points(), aptitude, ctx.peek(id).skill(params.skill()),
                unspent - params.points()));
    }
}
