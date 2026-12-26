package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * {@code discover-skill}: {@code entity} did something for the first time that a skill is for (struck with a sword,
 * was struck at, threw something), so skill {@code skill} appears in its {@code skills} at 0 (docs/creatures.md,
 * "Skills"). The rules that do the thing trigger it only when the skill is not there yet; it skips one that is, so
 * a skill is never reset. Deterministic. An entity that is gone is skipped.
 */
public final class DiscoverSkill implements Effect<DiscoverSkill.Params> {

    public static final DiscoverSkill INSTANCE = new DiscoverSkill();

    public record Params(@JsonProperty(required = true) String entity, @JsonProperty(required = true) String skill) {
        public Params {
            Check.of("entity").text(entity);
            Check.of("skill").text(skill);
        }
    }

    /** What was found. */
    public record Result(String entity, String skill) {
    }

    /** The result when there was nothing to find: {@code gone} or {@code known}. */
    public record Skipped(String skipped) {
    }

    @Override
    public String name() {
        return "discover-skill";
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
        if (ctx.peek(id).skills().containsKey(params.skill())) {
            ctx.result(new Skipped("known"));
            return;
        }
        ctx.update(id, entity -> {
            Map<String, Double> skills = new LinkedHashMap<>(entity.skills());
            skills.put(params.skill(), 0.0);
            return entity.withSkills(skills);
        });
        ctx.result(new Result(id, params.skill()));
    }
}
