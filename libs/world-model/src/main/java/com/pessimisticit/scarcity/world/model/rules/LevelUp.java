package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.AttributeGains;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Growth;
import com.pessimisticit.scarcity.world.model.Progression;

/**
 * {@code level-up}: {@code entity} reached character level {@code level}, which {@code experience} triggers once for
 * each whole level a share crosses. It gains {@link Progression#SKILL_POINTS_PER_LEVEL} {@code skillPoints}, and, if it
 * is damageable, the max hp of a level ({@link Growth#levelledUp}), {@code hp} keeping its share of it; an entity
 * with no {@code maxHp} starts from its current {@code hp}. One with {@code attributeGains} (a character, from its
 * race) adds them to its strength, dexterity and intelligence, which raises max hp too. Deterministic.
 * An entity that is gone is skipped.
 */
public final class LevelUp implements Effect<LevelUp.Params> {

    public static final LevelUp INSTANCE = new LevelUp();

    public record Params(@JsonProperty(required = true) String entity, @JsonProperty(required = true) int level) {
        public Params {
            Check.of("entity").text(entity);
            if (level < 2) {
                throw new IllegalArgumentException("level: must be >= 2, got " + level);
            }
        }
    }

    /**
     * What it has now, {@code maxHpGained} with what the attributes added. That, {@code maxHp} and {@code hp} are
     * absent for an entity with no hp, and {@code attributesGained} and {@code attributes} for one with no
     * {@code attributeGains}.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Result(String entity, int level, int skillPoints, Double maxHp, Double hp, Double maxHpGained,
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
        Growth growth = new Growth(ctx.peek(id).asOf(ctx.time()));
        ctx.update(id, current -> new Growth(current.asOf(ctx.time())).levelledUp());
        Entity after = ctx.peek(id);
        Entity before = growth.entity();
        Double gained = before.hp() == null ? null
                : after.maxHp() - (before.maxHp() == null ? before.hp() : before.maxHp());
        AttributeGains attributesGained = growth.attributeGains();
        ctx.result(new Result(id, params.level(), after.skillPoints(), after.maxHp(), after.hp(), gained,
                attributesGained, attributesGained == null ? null : after.attributes()));
    }
}
