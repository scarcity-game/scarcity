package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.AttributeGains;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Growth;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.Toughness;

/**
 * {@code level-up}: {@code entity} reached character level {@code level}, which {@code experience} triggers once for
 * each whole level a share crosses. It gains {@link Progression#SKILL_POINTS_PER_LEVEL} {@code skillPoints}, and, if it
 * is damageable, its {@code hpPerLevel} times its toughness factor ({@link Toughness#factor}), or by
 * default {@link Progression#HP_PER_LEVEL_FRACTION} of its max hp (which has the factor already), added to
 * {@code maxHp}, {@code hp} keeping its share of it ({@link Growth#withMaxHp}); an entity with no {@code maxHp}
 * starts from its current {@code hp}. One with
 * {@code attributeGains} (a character, from its race) adds them to its strength, dexterity and intelligence.
 * Deterministic.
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
     * What it has now; {@code maxHp}, {@code hp} and {@code maxHpGained} are absent for an entity with no hp, and
     * {@code attributesGained} and {@code attributes} for one with no {@code attributeGains}.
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
        Double gained = growth.entity().hp() == null ? null : growth.maxHpGained();
        ctx.update(id, current -> new Growth(current.asOf(ctx.time())).levelledUp());
        Entity after = ctx.peek(id);
        AttributeGains attributesGained = growth.attributeGains();
        ctx.result(new Result(id, params.level(), after.skillPoints(), after.maxHp(), after.hp(), gained,
                attributesGained, attributesGained == null ? null : after.attributes()));
    }
}
